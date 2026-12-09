package io.github.scooper4711.chroniclekeeper.record.rules

import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CampaignRulesTest {
    private val secondEdition = CampaignRules(Campaign.Pathfinder2)
    private val firstEdition = CampaignRules(Campaign.Pathfinder1)

    @Test
    fun secondEditionCampaignsNeedTwelveXpPerLevel() {
        assertEquals(12.0, secondEdition.xpPerLevel)
        assertEquals(3.0, firstEdition.xpPerLevel)
        assertEquals(12.0, CampaignRules(Campaign.Other("X")).xpPerLevel)
    }

    @Test
    fun onlySecondEditionCampaignsStartAboveFirstLevel() {
        assertEquals(listOf(1, 3, 5, 7), secondEdition.startingLevels)
        assertEquals(listOf(1), firstEdition.startingLevels)
        assertEquals(3, secondEdition.startingLevel(3))
        assertEquals(1, secondEdition.startingLevel(2))
        assertEquals(1, firstEdition.startingLevel(3))
    }

    @Test
    fun onlyStarfinderSocietySecondEditionHasNoFactions() {
        assertFalse(CampaignRules(Campaign.Starfinder2).hasFactions)
        assertTrue(secondEdition.hasFactions)
        assertTrue(CampaignRules(Campaign.Starfinder1).hasFactions)
    }

    @Test
    fun everyStarfinderSocietyAdventureAwardsFourXp() {
        for (kind in AdventureKind.entries) {
            assertEquals(4.0, CampaignRules(Campaign.Starfinder2).normalXP(kind), "$kind")
        }
    }

    @Test
    fun secondEditionAdventuresAwardTheirOwnXp() {
        assertEquals(4.0, secondEdition.normalXP(AdventureKind.Scenario))
        assertEquals(1.0, secondEdition.normalXP(AdventureKind.QuestSeries1))
        assertEquals(2.0, secondEdition.normalXP(AdventureKind.QuestSeries2))
        assertEquals(1.0, secondEdition.normalXP(AdventureKind.Bounty))
        assertEquals(12.0, secondEdition.normalXP(AdventureKind.Adventure))
        assertNull(secondEdition.normalXP(AdventureKind.Other))
    }

    @Test
    fun firstEditionOnlyScenariosAwardXp() {
        assertEquals(1.0, firstEdition.normalXP(AdventureKind.Scenario))
        assertNull(firstEdition.normalXP(AdventureKind.Bounty))
    }

    @Test
    fun firstEditionScenariosAwardReputation() {
        assertEquals(2.0, firstEdition.normalReputation(AdventureKind.Scenario))
        assertNull(firstEdition.normalReputation(AdventureKind.Adventure))
        assertEquals(4.0, secondEdition.normalReputation(AdventureKind.Scenario))
    }

    @Test
    fun slowTrackWaitsForTheGuideUpdateOnStarfinderSociety() {
        val starfinder = CampaignRules(Campaign.Starfinder2)
        val start = CampaignRules.starfinder2SlowTrackStart
        assertEquals(LocalDate.of(2026, 7, 30).atStartOfDay(ZoneOffset.UTC).toInstant(), start)
        assertFalse(starfinder.allowsSlowTrack(on = start.minusSeconds(1)))
        assertTrue(starfinder.allowsSlowTrack(on = start))
        assertTrue(starfinder.allowsSlowTrack(on = null))
        assertTrue(secondEdition.allowsSlowTrack(on = start.minusSeconds(1)))
        assertTrue(CampaignRules(Campaign.Starfinder1).allowsSlowTrack(on = Instant.EPOCH))
    }
}
