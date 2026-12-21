package io.github.scooper4711.chroniclekeeper.record.models

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Swift's `FactionAbbreviationTests`, test for test and under the same names. */
class FactionAbbreviationTest {
    @Test
    fun abbreviatesSecondEditionFactions() = assertAbbreviations(
        "Envoy's Alliance" to "EA", "Grand Archive" to "GA", "Horizon Hunters" to "HH",
        "Radiant Oath" to "RO", "Verdant Wheel" to "VW", "Vigilant Seal" to "VS"
    )

    @Test
    fun abbreviatesFirstEditionFactionsAsPaizoReportsThem() = assertAbbreviations(
        "The Concordance" to "TC", "Dark Archive" to "DA", "The Exchange" to "EX", "Grand Lodge" to "GL",
        "Liberty's Edge" to "LE", "Scarab Sages" to "SS", "Silver Crusade" to "SiC", "Sovereign Court" to "SOV"
    )

    @Test
    fun abbreviatesStarfinderFactionsAsPaizoReportsThem() = assertAbbreviations(
        "Acquisitives" to "ACQ", "Advocates" to "ADV", "Cognates" to "COG", "Dataphiles" to "DAT",
        "Exo-Guardians" to "EXO", "Manifold Host" to "MH", "Wayfinders" to "WAY",
        "Second Seekers (Ehu Hadif)" to "SS-E", "Second Seekers (Jadnura)" to "SS-JA",
        "Second Seekers (Luwazi Elsebo)" to "SS-LE", "Second Seekers (Roheas)" to "SS(R)",
        "Second Seekers (Sarmak)" to "SS-SAR"
    )

    @Test
    fun tellsTheSecondSeekersLeadersApart() {
        val character = CharacterSummary(
            "123456-701", Campaign.Starfinder1, "A. Player",
            factions = listOf(NamedValue("Second Seekers (Jadnura)", 3), NamedValue("Second Seekers (Roheas)", 7)),
            standing = listOf(NamedValue("Fame", 10))
        )
        assertEquals("SS-JA 3 · SS(R) 7 · Fame 10", FactionAbbreviation.summary(character))
    }

    @Test
    fun readsTheNameHoweverPaizoSpellsIt() {
        assertEquals("EX", FactionAbbreviation.of("The Exchange"))
        assertEquals("EX", FactionAbbreviation.of("Exchange"))
        assertEquals("EXO", FactionAbbreviation.of("Exo-Guardians"))
        assertEquals("EA", FactionAbbreviation.of("ENVOYS ALLIANCE"))
    }

    @Test
    fun unknownFactionsGetTheInitialsOfTheirFirstTwoWords() {
        assertEquals("NR", FactionAbbreviation.of("Nebula Rangers of Triaxus"))
        assertEquals("Prestige", FactionAbbreviation.of("Prestige"))
        assertEquals("", FactionAbbreviation.of(""))
        assertEquals("SL", FactionAbbreviation.of("Seeker's Lodge"))
        assertEquals("SL", FactionAbbreviation.of("Seeker’s Lodge"))
    }

    @Test
    fun summarizesFactionsThenStanding() {
        val character = CharacterSummary(
            "123456-2001", Campaign.Pathfinder2, "A. Player",
            factions = listOf(NamedValue("Envoy's Alliance", 12), NamedValue("Grand Archive", 4)),
            standing = listOf(NamedValue("Fame", 56), NamedValue("Total Reputation", 16))
        )
        assertEquals("EA 12 · GA 4 · Fame 56 · Total Reputation 16", FactionAbbreviation.summary(character))
    }

    @Test
    fun summarizesNothingAsAnEmptyLine() {
        val character = CharacterSummary("123456-2001", Campaign.Pathfinder2, "A. Player", emptyList(), emptyList())
        assertTrue(FactionAbbreviation.summary(character).isEmpty())
    }

    /**
     * The port's own: on a Turkish device the device's lowercase of "SILVER" is "sılver" and the uppercase of "i"
     * is "İ". The table and the initials take the language-neutral ones.
     */
    @Test
    fun readsCapitalsTheSameInEveryLanguage() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        try {
            assertEquals("SiC", FactionAbbreviation.of("SILVER CRUSADE"))
            assertEquals("IS", FactionAbbreviation.of("inner sea"))
        } finally {
            Locale.setDefault(before)
        }
    }

    private fun assertAbbreviations(vararg cases: Pair<String, String>) {
        for ((name, expected) in cases) {
            assertEquals(expected, FactionAbbreviation.of(name), "the faction \"$name\"")
        }
    }
}
