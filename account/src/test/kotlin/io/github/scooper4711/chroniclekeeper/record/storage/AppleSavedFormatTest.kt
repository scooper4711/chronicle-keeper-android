package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.creditTiming
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The settings and the ledger as the Apple app's released versions wrote them (`saved-format/ios/<version>/`, copied
 * from its `Tests/SavedFormats`; the folder's README says what isn't copied), read by Android's strict reader. Ported
 * from the Swift's `SavedFormatTests`, which says which releases each folder speaks for. The Apple files are the bare
 * map of characters, without Android's `{"format": 1, ...}` wrapper, so their text is read with `SavedFormat.json` and
 * the map serializers, not by `FileCharacterRepository`.
 */
class AppleSavedFormatTest {
    private val withLedger = listOf("1.2.0", "1.4.0", "1.5.0", "1.6.0")
    private val withFullSettings = listOf("1.0.0", "1.2.0", "1.5.0", "1.6.0")

    /** The session the settings hold a correction for. */
    private val session = PlayedSession(
        PlayedSessionFields(eventCode = "9001", sessionNumber = 1, characterName = "Valeria Stonebrook")
    )

    private fun file(version: String, name: String): URL? =
        javaClass.getResource("/saved-format/ios/$version/$name.json")

    private fun text(version: String, name: String): String =
        checkNotNull(file(version, name)) { "No Apple file $version/$name" }.readText()

    private fun wealth(version: String): CharacterWealth {
        val ledgers = SavedFormat.json.decodeFromString(WholeFiles.wealthSerializer, text(version, "wealth"))
        return assertNotNull(ledgers[CHARACTER], version)
    }

    private fun settings(version: String): CharacterSettings {
        val all = SavedFormat.json.decodeFromString(WholeFiles.settingsSerializer, text(version, "settings"))
        return assertNotNull(all[CHARACTER], version)
    }

    /**
     * What every version's file holds: starting funds, gold for two adventures, a Longsword sold after the second, a
     * potion and a Replay.
     */
    @Test
    fun todaysCodeReadsTheLedgerAVersionWrote() {
        for (version in withLedger) {
            val wealth = wealth(version)
            assertEquals(15 * GOLD, wealth.startingFunds, version)
            assertEquals(mapOf("9001#1" to 14 * GOLD, "9002#2" to 20 * GOLD), wealth.earned, version)
            assertEquals("9002#2", wealth.purchases["sword"]?.soldAfter, version)
            assertEquals("9001#1", wealth.purchases["potion"]?.boughtAfter, version)
            assertEquals(mapOf("9003#3" to true), wealth.replays, version)
        }
    }

    /** 1.0.0 had no ledger: there is no file of it, and its settings carry none. */
    @Test
    fun settingsFrom100HaveAnEmptyLedger() {
        assertNull(file("1.0.0", "wealth"))
        assertTrue(settings("1.0.0").wealth.isEmpty)
    }

    /** Written before a choice existed: no session has one, so each keeps its default (R2.13). */
    @Test
    fun anOlderLedgerHasNoCreditTimings() {
        for (version in listOf("1.2.0", "1.4.0")) {
            assertTrue(wealth(version).creditTimings.isEmpty(), version)
        }
    }

    @Test
    fun aLedgerFrom150KeepsItsChoice() {
        assertEquals(CreditTiming.AtOnce, wealth("1.5.0").creditTiming("9005#5"))
    }

    /**
     * "At once" was only ever offered at 1st level. Should the session now be reckoned above it, the stored choice
     * doesn't turn into one the player never made (`whenPlayed`): the credit waits, as in the version that wrote it.
     */
    @Test
    fun anAtOnceFrom150IsNoChoiceAboveFirstLevel() {
        val credit = SessionFactory.session(
            summary = "A Pathfinder Society Scenario designed for 5th- through 8th-level characters",
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 1.0, campaign = Campaign.Pathfinder2),
            sessionNumber = 5, eventCode = "9005"
        )
        assertEquals("9005#5", credit.keyWithinCharacter)
        for ((startingLevel, waitsForLevel) in listOf(1 to null, 3 to 5)) {
            val settings = CharacterSettings(startingLevel = startingLevel, wealth = wealth("1.5.0"))
            val progress = ProgressCalculator(Campaign.Pathfinder2).history(listOf(credit), settings).first()
            assertEquals(waitsForLevel, progress.waitsForLevel)
            assertFalse(progress.countsBelowLevel)
        }
    }

    /** What 1.5.0 added beside the choice: income and a pregen mark, none of which 1.4.0 has. */
    @Test
    fun appleLedgersReadWithTheirIncomeAndPregenMarks() {
        val newest = wealth("1.5.0")
        assertEquals(mapOf("9002#2" to 3 * GOLD), newest.earnedIncome)
        assertEquals(mapOf("9004#4" to 3), newest.pregenLevels)
        val oldest = wealth("1.4.0")
        assertTrue(oldest.earnedIncome.isEmpty() && oldest.pregenLevels.isEmpty())
    }

    /** What 1.6.0 added: the Chronicle number the player typed. */
    @Test
    fun aLedgerFrom160HasItsTypedNumber() {
        assertEquals(mapOf("9002#2" to 7), wealth("1.6.0").chronicleNumbers)
        assertTrue(wealth("1.5.0").chronicleNumbers.isEmpty())
    }

    /** Something in every field, so the strict reader meets every key the Apple app's settings have. */
    @Test
    fun todaysCodeReadsTheSettingsAVersionWrote() {
        for (version in withFullSettings) {
            val settings = settings(version)
            assertEquals(Track.Slow, settings.defaultTrack, version)
            assertEquals(3, settings.startingLevel, version)
            assertEquals("Owes A. Player a healing potion", settings.notes, version)
            assertEquals("portrait-1.png", settings.portraitFileName, version)
            assertEquals("https://pathbuilder.example/launch.html?build=1", settings.characterSheetLink, version)
            assertEquals(SessionOverride(track = Track.Slow, xp = 2.0), settings.overrideFor(session), version)
        }
    }

    /** 1.0.0 filed a correction under the session's ID only; later versions under its key too. */
    @Test
    fun aCorrectionIsFiledAsItsVersionDid() {
        assertEquals(setOf(session.id), settings("1.0.0").overrides.keys)
        for (version in listOf("1.2.0", "1.5.0", "1.6.0")) {
            assertEquals(setOf(session.id, session.keyWithinCharacter), settings(version).overrides.keys, version)
        }
    }

    /** 1.4.0's settings are all defaults, each written out. */
    @Test
    fun appleSettingsReadAsTheDefaults() {
        assertEquals(CharacterSettings(), settings("1.4.0"))
    }

    private companion object {
        const val CHARACTER = "123456-2001"
        const val GOLD = Money.COPPER_PER_GOLD
    }
}
