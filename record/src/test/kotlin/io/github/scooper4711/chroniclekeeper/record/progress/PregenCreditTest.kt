package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.SheetTransfer
import io.github.scooper4711.chroniclekeeper.record.wealth.adopt
import io.github.scooper4711.chroniclekeeper.record.wealth.file
import io.github.scooper4711.chroniclekeeper.record.wealth.reportedSessionKeys
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSession
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

/**
 * A pregen's Chronicle (R2.13): held until the character reaches the pregen's level, unless the character is at
 * 1st level, which applies it at once with gold as if at 1st level. Ported from the Swift's `PregenCreditTests`;
 * its `pregenLevelsMergePerSession` waits for sync (#86).
 */
class PregenCreditTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    private fun scenario(number: Int, levels: String): PlayedSession = SessionFactory.session(
        title = "#6-0$number: A Scenario",
        summary = "A Pathfinder Society Scenario designed for $levels characters",
        date = SessionFactory.defaultDate.plusSeconds(number * 86_400L), sessionNumber = number
    )

    private fun settings(startingLevel: Int = 1, pregens: Map<PlayedSession, Int>): CharacterSettings =
        CharacterSettings(
            startingLevel = startingLevel,
            wealth = CharacterWealth(pregenLevels = pregens.mapKeys { it.key.keyWithinCharacter })
        )

    private fun progress(session: PlayedSession, history: List<SessionProgress>): SessionProgress =
        assertNotNull(history.firstOrNull { it.session.id == session.id })

    private fun CharacterSettings.withXP(xp: Double, session: PlayedSession): CharacterSettings =
        withOverride(SessionOverride(xp = xp), session)

    @Test
    fun aLowerLevelCharacterWaitsForThePregensLevel() {
        val pregen = scenario(1, LEVELS_1_4)
        val history = pathfinder.history(listOf(pregen), settings(startingLevel = 3, pregens = mapOf(pregen to 4)))
        val held = progress(pregen, history)
        assertTrue(held.wasHeld && held.pregenLevel == 4 && !held.isOutOfLevelRange)
        // Nothing is credited yet: it waits for level 4, and its XP stays out of the totals until then.
        assertTrue(held.waitsForLevel == 4 && held.creditLevel == 4)
        assertEquals(0.0, held.totalXP)
        assertEquals("(not counted yet)", SessionCaption.note(held))
        assertEquals(4, held.goldLevel)
    }

    @Test
    fun itAppliesOnceTheCharacterReachesThePregensLevel() {
        val pregen = scenario(1, LEVELS_1_4)
        val catchUp = scenario(2, LEVELS_1_4)
        val settings = settings(startingLevel = 3, pregens = mapOf(pregen to 4)).withXP(12.0, catchUp)
        val history = pathfinder.history(listOf(pregen, catchUp), settings)
        val held = progress(pregen, history)
        assertTrue(held.wasHeld && held.creditLevel == 4 && held.waitsForLevel == null)
        assertTrue(held.applyOrder > progress(catchUp, history).applyOrder)
        assertEquals(16.0, held.totalXP)
    }

    @Test
    fun aFirstLevelCharacterAppliesItAtOnceWithFirstLevelGold() {
        val pregen = scenario(1, "3rd- through 6th-level")
        val applied = progress(pregen, pathfinder.history(listOf(pregen), settings(pregens = mapOf(pregen to 5))))
        assertTrue(!applied.wasHeld && applied.isOutOfLevelRange)
        assertTrue(applied.totalXP == 4.0 && applied.levelWhenPlayed == 1)
        assertEquals(1, applied.goldLevel)
    }

    @Test
    fun aPregenBelowTheCharactersLevelAppliesAtOnce() {
        val pregen = scenario(1, LEVELS_1_4)
        val history = pathfinder.history(listOf(pregen), settings(startingLevel = 3, pregens = mapOf(pregen to 1)))
        val applied = progress(pregen, history)
        assertTrue(!applied.wasHeld && applied.totalXP == 4.0)
    }

    @Test
    fun aHeldPregenChronicleStillLosesXPPastTheAdventuresHighestLevel() {
        val pregen = scenario(1, "3rd- through 4th-level")
        val catchUp = scenario(2, "3rd- through 4th-level")
        val settings = settings(startingLevel = 3, pregens = mapOf(pregen to 4))
            .withXP(50.0, pregen).withXP(12.0, catchUp)
        val held = progress(pregen, pathfinder.history(listOf(pregen, catchUp), settings))
        assertTrue(held.wasHeld && held.xpLost > 0 && held.waitsForLevel == null)
        assertTrue(SessionCaption.note(held).endsWith("lost)"))
    }

    /**
     * Outside the adventure's own levels (1st to 4th here), whether no character has it or the catalog's range
     * changed: no mark, so it neither waits for good nor loses its XP at the cap.
     */
    @Test
    fun aLevelOutsideTheAdventuresRangeIsNoMark() {
        val pregen = scenario(1, LEVELS_1_4)
        for (level in listOf(0, 5, 21, 99)) {
            val history =
                pathfinder.history(listOf(pregen), settings(startingLevel = 3, pregens = mapOf(pregen to level)))
            val applied = progress(pregen, history)
            assertTrue(applied.pregenLevel == null && !applied.wasHeld && applied.totalXP == 4.0, "level $level")
        }
    }

    @Test
    fun firstEditionGetsNoMark() {
        val pregen = scenario(1, LEVELS_1_4)
        val first = ProgressCalculator(Campaign.Pathfinder1)
        assertEquals(emptyList(), offered(pregen, campaign = Campaign.Pathfinder1))
        val history = first.history(listOf(pregen), settings(pregens = mapOf(pregen to 4)))
        assertNull(progress(pregen, history).pregenLevel)
        assertEquals(listOf(1, 3), offered(pregen))
    }

    // An adventure whose levels aren't known (Apple #265)

    /** paizo.com gives some adventures no description, and so no levels, as Starfinder Society's #1-15. */
    private val withoutLevels = SessionFactory.session(title = "SFS2 #1-15: Ruins of the World Soul", summary = "")

    @Test
    fun aPregenCanBeMarkedWithoutKnownLevels() {
        for (campaign in listOf(Campaign.Pathfinder2, Campaign.Starfinder2)) {
            for (level in listOf(1, 20)) {
                val settings = settings(pregens = mapOf(withoutLevels to level))
                val history = ProgressCalculator(campaign).history(listOf(withoutLevels), settings)
                assertEquals(level, progress(withoutLevels, history).pregenLevel)
            }
        }
    }

    @Test
    fun withoutKnownLevelsItWaitsForThePregensLevel() {
        val settings = settings(startingLevel = 3, pregens = mapOf(withoutLevels to 5))
        val held = progress(withoutLevels, pathfinder.history(listOf(withoutLevels), settings))
        assertTrue(held.pregenLevel == 5 && held.wasHeld && held.waitsForLevel == 5)
        assertTrue(held.goldLevel == 5 && held.totalXP == 0.0)
    }

    /** The port's own: once the pregen's level is reached all of its XP counts, as there is no level to cap it at. */
    @Test
    fun withoutKnownLevelsAHeldOneLosesNothingWhenItApplies() {
        val catchUp = scenario(9, LEVELS_1_4)
        val settings = settings(startingLevel = 3, pregens = mapOf(withoutLevels to 5)).withXP(200.0, withoutLevels)
            .withXP(24.0, catchUp)
        val applied = progress(withoutLevels, pathfinder.history(listOf(catchUp, withoutLevels), settings))
        assertTrue(applied.wasHeld && applied.waitsForLevel == null && applied.creditLevel == 5)
        assertEquals(listOf(0.0, 224.0), listOf(applied.xpLost, applied.totalXP))
    }

    @Test
    fun withoutKnownLevelsAFirstLevelCharacterStillAppliesItAtOnce() {
        val history = pathfinder.history(listOf(withoutLevels), settings(pregens = mapOf(withoutLevels to 5)))
        val applied = progress(withoutLevels, history)
        assertTrue(applied.pregenLevel == 5 && !applied.wasHeld)
        assertTrue(applied.totalXP == 4.0 && applied.goldLevel == 1)
    }

    /**
     * GM credit is a pregen of the adventure's lowest level (R2.13), which isn't known here: it applies as it did,
     * with no mark and nothing to choose.
     */
    @Test
    fun withoutKnownLevelsGMCreditAppliesAtOnceWithoutAChoice() {
        val credit = SessionFactory.session(
            title = "SFS2 #1-15: Ruins of the World Soul", summary = "",
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 1.0, campaign = Campaign.Starfinder2)
        )
        val applied = progress(credit, pathfinder.history(listOf(credit), CharacterSettings()))
        assertTrue(applied.pregenLevel == null && applied.heldLevel == null)
        assertTrue(!applied.wasHeld && applied.totalXP == 4.0)
    }

    /** Another device or a file can hold anything: a level no character has is still no mark. */
    @Test
    fun withoutKnownLevelsALevelNoCharacterHasIsNoMark() {
        for (level in listOf(0, 21, 99)) {
            val settings = settings(startingLevel = 3, pregens = mapOf(withoutLevels to level))
            val history = pathfinder.history(listOf(withoutLevels), settings)
            assertNull(progress(withoutLevels, history).pregenLevel, "level $level")
        }
    }

    private fun offered(
        session: PlayedSession,
        marked: Int? = null,
        campaign: Campaign = Campaign.Pathfinder2
    ): List<Int> {
        val calculator = ProgressCalculator(campaign)
        val marks = marked?.let { mapOf(session to it) }.orEmpty()
        val history = calculator.history(listOf(session), settings(pregens = marks))
        return progress(session, history).offeredPregenLevels
    }

    @Test
    fun onlyThePregensThereAreAreOffered() {
        assertEquals(listOf(1, 3), offered(scenario(1, LEVELS_1_4)))
        assertEquals(listOf(3, 5), offered(scenario(1, "3rd- through 6th-level")))
        assertEquals(listOf(1, 3, 5), offered(withoutLevels))
    }

    @Test
    fun nothingIsOfferedWhereNoPregenFits() {
        assertEquals(emptyList(), offered(scenario(1, "2nd-level")))
        assertEquals(emptyList(), offered(scenario(1, "7th- through 10th-level")))
        assertEquals(emptyList(), offered(scenario(1, LEVELS_1_4), campaign = Campaign.Pathfinder1))
    }

    /**
     * 0.3.0 to 0.4.0 offered every level. Such a mark counts as before, so that nobody's XP changes, and stays on
     * offer, so that the menu shows it.
     */
    @Test
    fun anotherLevelMarkedBeforeStillCountsAndShows() {
        val pregen = scenario(1, LEVELS_1_4)
        assertEquals(listOf(1, 3, 4), offered(pregen, marked = 4))
        assertEquals(listOf(1, 3), offered(pregen, marked = 3))
        assertEquals(listOf(9), offered(scenario(1, "7th- through 10th-level"), marked = 9))
        val history = pathfinder.history(listOf(pregen), settings(startingLevel = 3, pregens = mapOf(pregen to 4)))
        val held = progress(pregen, history)
        assertTrue(held.pregenLevel == 4 && held.waitsForLevel == 4)
    }

    @Test
    fun gmCreditIsOfferedNoMarkAndAStoredOneChangesNothing() {
        val credit = DuplicateFactory.session("#6-04: An Enkindled Carnival", day = 1, isGameMaster = true)
        assertTrue(credit.isGameMaster)
        assertEquals(emptyList(), offered(credit))
        val history = pathfinder.history(listOf(credit), settings(startingLevel = 3, pregens = mapOf(credit to 4)))
        val applied = progress(credit, history)
        assertTrue(applied.pregenLevel == null && !applied.wasHeld && applied.totalXP == 4.0)
    }

    @Test
    fun anUnmarkedSessionIsCreditedAsBefore() {
        val session = scenario(1, LEVELS_1_4)
        val applied = progress(session, pathfinder.history(listOf(session), CharacterSettings()))
        assertTrue(applied.pregenLevel == null && !applied.wasHeld && applied.totalXP == 4.0)
        assertEquals(1, applied.goldLevel)
    }

    // Storage

    /**
     * A 0.2.0 ledger, without the key, and one with it are read and written back byte for byte by Android's own
     * writer, so a ledger without pregens doesn't gain the key at its next save. 0.2.0's whole golden ledger is
     * `SavedFormat02Test`'s.
     */
    @Test
    fun aLedgerFileIsWrittenBackAsItWasRead() {
        for (text in listOf(OLD_LEDGER, PREGEN_LEDGER)) {
            val read = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), text)
            assertEquals(text, SavedFormat.json.encodeToString(CharacterWealth.serializer(), read))
        }
        val read = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), PREGEN_LEDGER)
        assertEquals(mapOf("1234#2" to 3), read.pregenLevels)
    }

    @Test
    fun aMovedSessionTakesItsPregenAlong() {
        val settings = CharacterSettings(wealth = CharacterWealth(pregenLevels = mapOf("1234#7" to 3)))
        assertEquals(setOf("1234#7"), settings.reportedSessionKeys)
        val taken = settings.takeSession("1234#7")
        val transfer = assertNotNull(taken.transfer)
        assertTrue(taken.settings.wealth.pregenLevels.isEmpty())
        val session = SessionFactory.session(title = "#6-05: Ashes Over Highhelm", sessionNumber = 2)
        val filed = taken.settings.file(transfer, session)
        assertEquals(mapOf(session.keyWithinCharacter to 3), filed.wealth.pregenLevels)
    }

    @Test
    fun anUnreportedSheetTakesItsPregenToItsSession() {
        val sheetKey = UnreportedSheet.key("a")
        val settings = CharacterSettings(
            wealth = CharacterWealth(
                sheetReadings = mapOf(sheetKey to UnreportedFactory.reading()), pregenLevels = mapOf(sheetKey to 3)
            )
        )
        val session = SessionFactory.session(title = "#6-05: Ashes Over Highhelm", sessionNumber = 2)
        val adopted = settings.adopt(sheetKey, session, pendingFile = "")
        assertEquals(mapOf(session.keyWithinCharacter to 3), adopted.wealth.pregenLevels)
    }

    @Test
    fun filingKeepsTheSessionsOwnPregen() {
        val session = SessionFactory.session(title = "#6-05: Ashes Over Highhelm", sessionNumber = 2)
        val own = CharacterSettings(wealth = CharacterWealth(pregenLevels = mapOf(session.keyWithinCharacter to 2)))
        val filed = own.file(SheetTransfer(pregenLevel = 4), session)
        assertEquals(mapOf(session.keyWithinCharacter to 2), filed.wealth.pregenLevels)
    }

    private companion object {
        const val LEVELS_1_4 = "1st- through 4th-level"

        val OLD_LEDGER = """
            {
                "earned": {
                    "1234#1": 1400
                },
                "purchases": {},
                "sheetReadings": {},
                "replays": {}
            }
        """.trimIndent()

        val PREGEN_LEDGER = """
            {
                "earned": {},
                "purchases": {},
                "sheetReadings": {},
                "replays": {},
                "pregenLevels": {
                    "1234#2": 3
                }
            }
        """.trimIndent()
    }
}
