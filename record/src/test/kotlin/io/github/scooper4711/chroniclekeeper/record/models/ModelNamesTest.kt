package io.github.scooper4711.chroniclekeeper.record.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModelNamesTest {
    @Test
    fun `reads campaign codes`() {
        val cases = listOf(
            "PFS" to Campaign.Pathfinder1, "pfs(1ed)" to Campaign.Pathfinder1, "PFS(2ed)" to Campaign.Pathfinder2,
            "PFS2" to Campaign.Pathfinder2, "SFS" to Campaign.Starfinder1, "SFS(1ED)" to Campaign.Starfinder1,
            "SFS2" to Campaign.Starfinder2, "SFS(2ed)" to Campaign.Starfinder2, " XYZ " to Campaign.Other("XYZ")
        )
        for ((code, expected) in cases) {
            assertEquals(expected, Campaign(code), "the code \"$code\"")
        }
    }

    @Test
    fun `campaigns have names and an order`() {
        val campaigns = listOf(
            Campaign.Pathfinder2, Campaign.Starfinder2, Campaign.Pathfinder1, Campaign.Starfinder1,
            Campaign.Other("XYZ")
        )
        assertEquals(listOf(0, 1, 2, 3, 4), campaigns.map { it.sortOrder })
        assertEquals(listOf("PFS2", "SFS2", "PFS1", "SFS1", "XYZ"), campaigns.map { it.shortName })
        assertTrue(campaigns.map { it.displayName }.all { it.isNotEmpty() })
        assertEquals("XYZ", Campaign.Other("XYZ").displayName)
    }

    @Test
    fun `adventure kinds have names`() {
        assertEquals(
            listOf("Scenario", "Quest", "Quest", "Bounty", "Adventure", "Other"),
            AdventureKind.entries.map { it.displayName }
        )
        assertTrue(AdventureKind.Bounty.isRepeatable)
        assertFalse(AdventureKind.Scenario.isRepeatable)
    }

    @Test
    fun `level ranges read as text`() {
        val range = LevelRange(lowest = 7, highest = 3)
        assertEquals("Levels 3–7", range.displayText)
        assertEquals("3–7", range.shortText)
        assertEquals("Level 1", LevelRange(lowest = 1, highest = 1).displayText)
        assertEquals("1", LevelRange(lowest = 1, highest = 1).shortText)
    }

    @Test
    fun `tracks scale rewards`() {
        assertEquals(0.5, Track.Slow.rewardFactor)
        assertEquals(1.0, Track.Normal.rewardFactor)
        assertEquals(listOf("Normal", "Slow"), Track.entries.map { it.displayName })
    }

    @Test
    fun `finds symbols by faction name`() {
        assertEquals("libertysedge", FactionArt.symbolName("Liberty's Edge"))
        assertEquals("theexchange", FactionArt.symbolName("Exchange"))
        assertEquals("exoguardians", FactionArt.symbolName("Exo-Guardians"))
        assertEquals("horizonhunters", FactionArt.symbolName("Horizon Hunters"))
        assertEquals("envoysalliance", FactionArt.symbolName("Envoy's Alliance"))
        assertEquals("totalreputation", FactionArt.symbolName("Total Reputation"))
        assertTrue(FactionArt.symbolName("Unknown Faction").isEmpty())
    }

    /**
     * The Swift test compares the names with the pictures in the Apple app's resources folder. This repository has
     * no emblems yet (they come with the app module), so for now it checks the names a picture file is looked up by:
     * each is normalized, and each is found as it is. The comparison with the files belongs to the app module.
     */
    @Test
    fun `every available symbol is shipped`() {
        for (name in FactionArt.available) {
            assertTrue(name.all { it in 'a'..'z' || it in '0'..'9' }, "$name is lowercase letters and digits only")
            assertEquals(name, FactionArt.symbolName(name))
        }
    }
}
