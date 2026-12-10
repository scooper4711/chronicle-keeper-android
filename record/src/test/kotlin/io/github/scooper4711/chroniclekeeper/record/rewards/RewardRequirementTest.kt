package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.RewardPointType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Reward requirements, read from the real lists. */
class RewardRequirementTest {
    @Test
    fun theFixtureIsWhole() {
        val offers = RewardConditions.offers()
        assertEquals(333, offers.size)
        fun count(kind: RewardOffer.Kind, campaign: Campaign) =
            offers.count { it.kind == kind && it.campaign == campaign }
        assertEquals(195, count(RewardOffer.Kind.ChronicleBoon, Campaign.Pathfinder2))
        assertEquals(25, count(RewardOffer.Kind.GameReward, Campaign.Pathfinder2))
        assertEquals(93, count(RewardOffer.Kind.ChronicleBoon, Campaign.Starfinder1))
        assertEquals(20, count(RewardOffer.Kind.GameReward, Campaign.Starfinder1))
    }

    @Test
    fun census() {
        val offers = RewardConditions.offers()
        val requirements = offers.map(RewardRequirementParser::requirement)
        val counts = requirements.groupingBy { it.kindName }.eachCount()
        assertEquals(mapOf("played" to 289, "reputation" to 39, "sessions" to 1, "unknown" to 4), counts)
        val unknown = offers.zip(requirements).filter { it.second == RewardRequirement.Unknown }.map { it.first.name }
        assertEquals(
            listOf(
                "Companions of the Stolen Lands", "Starfinder Forum Member (Fleeting Truth)",
                "Awakened from Rel-State", "Grifter"
            ),
            unknown
        )
    }

    @Test
    fun everyAdventureCanBeLookedFor() {
        val adventures = RewardConditions.offers().map(RewardRequirementParser::requirement).flatMap { it.adventures }
        assertTrue(adventures.all { it.code.isNotEmpty() || it.nameKeys.isNotEmpty() })
        assertEquals(101, adventures.count { it.code.isNotEmpty() })
    }

    @Test
    fun namedAfterItsNumberedAdventure() {
        val cases = listOf(
            "PFS (2ed) Scenario #1\u201303: Escaping the Grave" to "1-03",
            "PFS (2ed) Scenario #1\u201304: Bandits of Immenwood Boon A" to "1-04",
            "PFS (2ed) Scenario #1-04: Bandits of Immenwood Boon B" to "1-04",
            "PFS (2ed) Quest #2: Unforgiving Fire Boon B" to "Quest 2",
            "PFS (2ed) Quest #12: Putrid Seeds" to "Quest 12"
        )
        for ((name, code) in cases) {
            assertEquals(listOf(code), RewardConditions.requirement(name).adventures.map { it.code }, name)
        }
    }

    @Test
    fun namedAfterItsTitledAdventure() {
        val module = RewardConditions.requirement("Pathfinder Module: The Fall of Plaguestone Boon B")
        val title = "Pathfinder Module: The Fall of Plaguestone"
        assertEquals(listOf(RewardAdventure(titles = listOf(title))), module.adventures)
        val volume = RewardConditions.requirement(
            "Pathfinder Adventure Path #147: Tomorrow Must Burn (Age of Ashes 3 of 6) Boon A"
        )
        assertEquals(listOf(""), volume.adventures.map { it.code })
        assertEquals(
            listOf("Pathfinder Adventure Path #147: Tomorrow Must Burn (Age of Ashes 3 of 6)"),
            volume.adventures.first().titles
        )
        val intro = RewardConditions.requirement("PFS (2ed) Intro #1: The Second Confirmation")
        assertEquals(listOf("1secondconfirmation"), intro.adventures.first().nameKeys)
    }

    @Test
    fun readsTheConditionsNumber() {
        val cases = listOf(
            "PFS (2ed) Scenario #3-07: Infernal Magistrix\u2019s Blessing" to "3-07",
            "PFS (2ed) Scenario #6-03: Is There a Doctor in the House?" to "6-03",
            "PFS (2ed) Scenario #7-99: The Centipede Savior" to "7-99",
            "Iceferry Lodge Gear" to "1-10",
            "AbadarCorp Endorsement (SFS 3-00: The Last Bite)" to "3-00",
            "Temporal Insight (Dawning Fate)" to "6-16"
        )
        for ((name, code) in cases) {
            assertEquals(listOf(code), RewardConditions.requirement(name).adventures.map { it.code }, name)
        }
    }

    @Test
    fun theNamesNumberOutranksATitle() {
        val cases = listOf(
            Triple("PFS (2ed) Scenario #4-03: Stalwart Shield", "4-03", "Linnorm's Legacy"),
            Triple("PFS (2ed) Scenario #6-14: Alicorn's Blessing", "6-14", "Twice in Steel"),
            Triple(
                "Planar Preparations (SFS #5-06: Tarnished Legacy: Historia\u2019s Holdout)", "5-06",
                "Tarnished Legacy: Historia's Holdout"
            )
        )
        for ((name, code, title) in cases) {
            val adventure = RewardConditions.requirement(name).adventures.first()
            assertEquals(code, adventure.code, name)
            assertEquals(listOf(title), adventure.titles, name)
        }
    }

    @Test
    fun goesByTheConditionsTitle() {
        val cases = listOf(
            "Extinction Curse: The Show Must Go On - Snare Training" to listOf("The Show Must Go On"),
            "Hellbreakers: Loyal Friend" to listOf("Hellbreakers, Part 2"),
            "Adventuring with Amiri" to listOf("The Blade's Legacy"),
            "Stolen Fate: The Choosing\u2013Holding Out for a Harrow" to
                listOf("The Choosing (Stolen Fate #1)", "The Choosing"),
            "Friendly Tumbleweed (Mechageddon!)" to listOf("Colossus Clash (part 1 of Mechageddon!)", "Colossus Clash"),
            "Pathfinder Adventure Path: Abomination Vaults - Ghost Hunter" to listOf("Ruins of Gauntlight"),
            "Loaned Ship: Sunrise Maiden (Dead Suns Adventure Path)" to listOf("Incident at Absalom Station")
        )
        for ((name, titles) in cases) {
            val requirement = RewardConditions.requirement(name)
            assertEquals(RewardRequirement.Played(listOf(RewardAdventure(titles = titles)), false), requirement, name)
        }
    }

    @Test
    fun anyPartOfASeries() {
        val cases = listOf(
            "PFS (2ed) Adventure: Menace Under Otari (Beginner Box)" to "Menace Under Otari",
            "Strength of Thousands - Magaambyan Attendant" to "Strength of Thousands",
            "Year of the Scoured Stars" to "Scoured Stars",
            "Friend to the Ghorans (Frozen Ambitions)" to "Frozen Ambitions"
        )
        for ((name, series) in cases) {
            val requirement = RewardConditions.requirement(name)
            val expected = RewardRequirement.Played(listOf(RewardAdventure(titles = listOf(series))), false)
            assertEquals(expected, requirement, name)
        }
    }

    @Test
    fun eitherAndEach() {
        val either = RewardConditions.requirement("Lantern Lodge Gear")
        assertEquals(listOf("1-06", "2-02"), either.adventures.map { it.code })
        assertEquals(RewardRequirement.Played(either.adventures, needsAll = false), either)
        val each = RewardConditions.requirement("Open Road Lodge Gear")
        assertEquals(listOf("1-16", "1-17"), each.adventures.map { it.code })
        assertEquals(RewardRequirement.Played(each.adventures, needsAll = true), each)
    }

    @Test
    fun readsAStatus() {
        val cases = listOf(
            Triple("Skillful Mentor (Envoy's Alliance)", 20, "Envoy's Alliance"),
            Triple("Heroic Hustle (Horizon Hunters)", 60, "Horizon Hunters"),
            Triple("Expert Hireling", 20, ""), Triple("Professional Hireling", 60, ""),
            Triple("Master Hireling", 120, "")
        )
        for ((name, points, faction) in cases) {
            assertEquals(RewardRequirement.Reputation(points, faction), RewardConditions.requirement(name), name)
        }
    }

    @Test
    fun readsAReputationNumber() {
        val cases = listOf(
            Triple("Purveyor of Fortunes (Acquisitives)", 5, "Acquisitives"),
            Triple("Acquisitives Champion", 15, "Acquisitives"),
            Triple("Seeker of Knowledge (Second Seekers: Ehu Hadif)", 5, "Second Seekers (Ehu)"),
            Triple("Second Seekers (Luwazi Elsebo) Champion", 15, "Second Seekers (Luwazi Elsebo)"),
            Triple("Manifold Host Champion", 15, "Manifold Host")
        )
        for ((name, points, faction) in cases) {
            assertEquals(RewardRequirement.Reputation(points, faction), RewardConditions.requirement(name), name)
        }
    }

    @Test
    fun readsASessionCount() {
        assertEquals(RewardRequirement.Sessions(2), RewardConditions.requirement("Wayfinder"))
    }

    private fun offer(type: String, name: String, summary: String): RewardOffer =
        RewardOffer(checkNotNull(RewardPointType.parse(type)), name, summary)

    @Test
    fun unknownWordings() {
        val game = "Game Rewards - PFS(2ed)"
        val first = "Game Rewards - PFS"
        val cases = listOf(
            offer(game, "No Condition", "Does something useful."),
            offer(game, "New Status", "Must be Adored by Sample Faction to obtain."),
            offer(first, "No Ladder", "Must be Liked by Sample Lodge to obtain."),
            offer(game, "Both", "Must have played 1-01: One OR 1-02: Two AND 1-03: Three to obtain."),
            offer(game, "Other", "Must be a Venture-Captain to obtain."),
            offer("Chronicle Boons - PFS(2ed)", "Other Boon", "Must complete the trial to download.")
        )
        for (case in cases) {
            assertEquals(RewardRequirement.Unknown, RewardRequirementParser.requirement(case), case.name)
        }
    }

    @Test
    fun numbersInsideWordsAreNotCodes() {
        assertTrue(RewardRequirementParser.code("The Liberation of Locus-1").isEmpty())
        assertTrue(RewardRequirementParser.code("Iteration-177's Attention").isEmpty())
        assertTrue(RewardRequirementParser.code("Pathfinder Adventure Path #146: Cult of Cinders").isEmpty())
        assertFalse(RewardRequirementParser.code("Pathfinder Bounty #19: The Road").isEmpty())
        assertEquals("1-06", RewardRequirementParser.code("PFS(2ed) 1-06: Lost on the Spirit Road"))
    }
}
