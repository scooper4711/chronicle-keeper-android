package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Reward eligibility. */
class RewardEligibilityTest {
    private val doctor = "PFS (2ed) Scenario #6-03: Is There a Doctor in the House?"
    private val sixOhThree = "#6-03: Sample Scenario 3"

    @Test
    fun playingEarnsTheBoon() {
        val record = RewardFactory.record(playing = listOf(sixOhThree))
        val claims = RewardFactory.eligibility().claimable(record, emptyList())
        val claim = claims.first()
        assertEquals(1, claims.size)
        assertEquals(doctor, claim.title)
        assertEquals("You played $sixOhThree", claim.reason)
        assertEquals(listOf(record.sessions[0].id), claim.sessionIDs)
        assertTrue(claim.faction.isEmpty())
        assertFalse(claim.isChoice)
    }

    @Test
    fun anOwnedBoonIsNotOffered() {
        val record = RewardFactory.record(playing = listOf(sixOhThree, "#1-05: Sample Scenario 5"))
        // Two sessions also earn the Wayfinder, which the character has too.
        val owned = listOf("pfs (2ed) scenario #6\u201303:  Is there a Doctor in the House?", "Wayfinder")
        assertEquals(listOf("PFS (2ed) Scenario #1-05: Trailblazer\u2019s Bounty"), RewardFactory.claims(record, owned))
    }

    @Test
    fun nothingWithoutSessions() {
        assertTrue(RewardFactory.claims(RewardFactory.record()).isEmpty())
    }

    @Test
    fun letteredBoonsAreOneChoice() {
        val record = RewardFactory.record(playing = listOf("#1-04: Sample Scenario 4"))
        val claims = RewardFactory.eligibility().claimable(record, emptyList())
        val claim = claims.first()
        assertEquals(1, claims.size)
        assertTrue(claim.isChoice)
        assertEquals(
            listOf(
                "PFS (2ed) Scenario #1\u201304: Bandits of Immenwood Boon A",
                "PFS (2ed) Scenario #1-04: Bandits of Immenwood Boon B"
            ),
            claim.offers.map { it.name }
        )
        assertEquals("PFS (2ed) Scenario #1-04: Bandits of Immenwood: Boon A or Boon B", claim.title)
    }

    @Test
    fun oneLetteredBoonRulesOutTheOthers() {
        val owned = listOf(
            "PFS (2ed) Scenario #1\u201304: Bandits of Immenwood Boon A",
            "PFS (2ed) Scenario #1-04: Bandits of Immenwood Boon B"
        )
        for (name in owned) {
            val record = RewardFactory.record(playing = listOf("#1-04: Sample Scenario 4"))
            assertTrue(RewardFactory.claims(record, listOf(name)).isEmpty(), name)
        }
    }

    @Test
    fun unletteredBoonsStaySeparate() {
        val title = "Pathfinder Adventure Path #187: The Seventh Arch (Gatewalkers 1 of 3)"
        val record = RewardFactory.record(playing = listOf(title))
        val stargazer = "Gatewalkers: The Seventh Arch \u2013 Stargazer"
        val bubble = "Gatewalkers: The Seventh Arch \u2013 On the Bubble"
        assertEquals(listOf(bubble, stargazer), RewardFactory.claims(record))
        assertEquals(listOf(bubble), RewardFactory.claims(record, listOf(stargazer)))
    }

    @Test
    fun aVolumeEarnsItsSeriesBoon() {
        val title = "Pathfinder Adventure Path #169: Kindled Magic (Strength of Thousands 1 of 6)"
        assertEquals(
            listOf(
                "Strength of Thousands - Magaambyan Attendant", "Strength of Thousands: Kindled Magic - Study Group",
                "Strength of Thousands: Kindled Magic - Expanded Summoning"
            ),
            RewardFactory.claims(RewardFactory.record(playing = listOf(title)))
        )
    }

    @Test
    fun aDifferentNumberIsADifferentAdventure() {
        assertTrue(RewardFactory.claims(RewardFactory.record(playing = listOf("#9-98: Twice in Steel"))).isEmpty())
        val record = RewardFactory.record(playing = listOf("#6-14: Twice in Steel"))
        assertEquals(listOf("PFS (2ed) Scenario #6-14: Alicorn's Blessing"), RewardFactory.claims(record))
    }

    @Test
    fun aShortTitleMatchesWhole() {
        val short = RewardFactory.record(playing = listOf("Adventure: Stage Fright Night"))
        assertTrue(RewardFactory.claims(short).isEmpty())
        val volume = "Pathfinder Adventure Path #204: Stage Fright (Curtain Call 1 of 3)"
        val record = RewardFactory.record(playing = listOf(volume))
        assertEquals(2, RewardFactory.claims(record).size)
    }

    @Test
    fun gameMasterCreditCounts() {
        val summary = CharacterSummary("123456-2001", Campaign.Pathfinder2, "Sample Hero", emptyList(), emptyList())
        val session = SessionFactory.session(
            title = sixOhThree,
            points = SessionPoints(achievementPoints = 0.0, gmCredits = 4.0, campaign = Campaign.Pathfinder2)
        )
        val record = CharacterRoster(listOf(summary), listOf(session)).characters[0]
        assertEquals(listOf(doctor), RewardFactory.claims(record))
    }

    @Test
    fun reputationEarnsRewards() {
        val factions = listOf(NamedValue("Envoy's Alliance", 14), NamedValue("Horizon Hunters", 22))
        val claims = RewardFactory.eligibility().claimable(RewardFactory.record(factions = factions), emptyList())
        assertEquals(
            listOf("Rugged Mentor (Horizon Hunters)", "Horizon Hunters Gear", "Expert Hireling"),
            claims.map { it.title }
        )
        assertEquals(listOf("Horizon Hunters", "Horizon Hunters", "Horizon Hunters"), claims.map { it.faction })
        assertEquals("You have 22 reputation with Horizon Hunters; it takes 20", claims[0].reason)
        assertTrue(claims[0].sessionIDs.isEmpty())
    }

    @Test
    fun anyFactionUsesTheBest() {
        val factions = listOf(NamedValue("Grand Archive", 61), NamedValue("Radiant Oath", 130))
        val claims = RewardFactory.eligibility().claimable(RewardFactory.record(factions = factions), emptyList())
        val hireling = assertNotNull(claims.firstOrNull { it.title == "Master Hireling" })
        assertEquals("Radiant Oath", hireling.faction)
        assertTrue(claims.any { it.title == "Heroic Recall (Grand Archive)" })
    }

    @Test
    fun sessionsEarnTheWayfinder() {
        assertTrue(RewardFactory.claims(RewardFactory.record(playing = listOf("#9-01: Sample Scenario 1"))).isEmpty())
        val record = RewardFactory.record(playing = listOf("#9-01: Sample Scenario 1", "#9-02: Sample Scenario 2"))
        val claims = RewardFactory.eligibility().claimable(record, emptyList())
        assertEquals(listOf("Wayfinder"), claims.map { it.title })
        assertEquals("You have played 2 sessions; it takes 2", claims[0].reason)
    }

    @Test
    fun aRepeatEarnsNoReward() {
        val repeat = "#9-01: Sample Scenario 1"
        assertTrue(RewardFactory.claims(RewardFactory.record(playing = listOf(repeat, repeat))).isEmpty())
    }

    @Test
    fun eitherAndEach() {
        val sea = RewardFactory.record(playing = listOf("#2-02: Sample Scenario 22"))
        assertEquals(listOf("Lantern Lodge Gear"), RewardFactory.claims(sea))
        val part1 = "#1-16: Sample Crown Part 1: Sample Opal"
        val part2 = "#1-17: Sample Crown Part 2: Sample Monarch"
        val half = RewardFactory.claims(RewardFactory.record(playing = listOf(part1)))
        assertFalse("Open Road Lodge Gear" in half)
        val record = RewardFactory.record(playing = listOf(part1, part2))
        val both = RewardFactory.eligibility().claimable(record, emptyList())
        val gear = assertNotNull(both.firstOrNull { it.title == "Open Road Lodge Gear" })
        assertEquals("You played $part1 and $part2", gear.reason)
        assertEquals(2, gear.sessionIDs.size)
    }

    @Test
    fun starfinderFactions() {
        val factions = listOf(
            NamedValue("Second Seekers (Ehu Hadif)", 6), NamedValue("Acquisitives", 15), NamedValue("Wayfinders", 4)
        )
        val record = RewardFactory.record(
            Campaign.Starfinder1, factions, listOf("#3-00: Sample Scenario 0")
        )
        assertEquals(
            listOf(
                "AbadarCorp Endorsement (SFS 3-00: The Last Bite)", "Purveyor of Fortunes (Acquisitives)",
                "Acquisitives Champion", "Seeker of Knowledge (Second Seekers: Ehu Hadif)"
            ),
            RewardFactory.claims(record)
        )
    }

    @Test
    fun aTitleFindsANumberedSession() {
        val record = RewardFactory.record(Campaign.Starfinder1, playing = listOf("#6-10: The Death of Kortus IV"))
        assertEquals(listOf("Hero\u2019s Commendation (The Death of Kortus IV)"), RewardFactory.claims(record))
    }

    @Test
    fun campaignsStayApart() {
        val record = RewardFactory.record(
            Campaign.Starfinder2, playing = listOf("#3-00: Sample Scenario 0", "#6-03: Sample Scenario 3")
        )
        assertTrue(RewardFactory.claims(record).isEmpty())
    }

    @Test
    fun factionNames() {
        assertTrue(Claimant.isFaction("Sample Seekers (Alpha Beta)", "Sample Seekers (Alpha)"))
        assertTrue(Claimant.isFaction("Sample Guild", "the Sample Guild"))
        assertFalse(Claimant.isFaction("Sample Seekers", "Sample Seekers (Gamma)"))
        assertFalse(Claimant.isFaction("Sample Lodge", "Sample Archive"))
        assertFalse(Claimant.isFaction("Sample Lodge", ""))
    }
}
