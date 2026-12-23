package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.creditTiming
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The ledger as the Apple app's released versions wrote it (`saved-format/ios/<version>/`, copied from its
 * `Tests/SavedFormats`, see the folder's README), read by Android's strict reader. Ported from the Swift's
 * `SavedFormatTests`. The Apple files are the bare map of characters, without Android's `{"format": 1, ...}`
 * wrapper, so their text is read with `SavedFormat.json` and the map serializers, not by `FileCharacterRepository`.
 */
class AppleSavedFormatTest {
    private val versions = listOf("1.4.0", "1.5.0")

    private fun text(version: String, file: String): String =
        checkNotNull(javaClass.getResource("/saved-format/ios/$version/$file.json")) { "No Apple file $version/$file" }
            .readText()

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
        for (version in versions) {
            val wealth = wealth(version)
            assertEquals(15 * GOLD, wealth.startingFunds, version)
            assertEquals(mapOf("9001#1" to 14 * GOLD, "9002#2" to 20 * GOLD), wealth.earned, version)
            assertEquals("9002#2", wealth.purchases["sword"]?.soldAfter, version)
            assertEquals("9001#1", wealth.purchases["potion"]?.boughtAfter, version)
            assertEquals(mapOf("9003#3" to true), wealth.replays, version)
        }
    }

    /** Written before a choice existed: no session has one, so each keeps its default (R2.13). */
    @Test
    fun aLedgerFrom140HasNoCreditTimings() {
        assertTrue(wealth("1.4.0").creditTimings.isEmpty())
    }

    @Test
    fun aLedgerFrom150KeepsItsChoice() {
        assertEquals(CreditTiming.AtOnce, wealth("1.5.0").creditTiming("9005#5"))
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

    /** The settings beside the ledgers hold the defaults, and the strict reader takes every key of them. */
    @Test
    fun appleSettingsReadAsTheDefaults() {
        for (version in versions) {
            val settings = settings(version)
            assertEquals(CharacterSettings(), settings, version)
            assertEquals(Track.Normal, settings.defaultTrack, version)
        }
    }

    private companion object {
        const val CHARACTER = "123456-2001"
        const val GOLD = Money.COPPER_PER_GOLD
    }
}
