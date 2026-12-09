package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressCalculatorTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)
    private val starfinder = ProgressCalculator(Campaign.Starfinder2)

    @Test
    fun fullReputationMeansNormalTrack() {
        val progress = pathfinder.progress(SessionFactory.session(reputation = 4.0), CharacterSettings())
        assertEquals(Track.Normal, progress.track)
        assertEquals(TrackSource.Inferred, progress.trackSource)
        assertEquals(4.0, progress.xp)
        assertEquals(XPSource.Rules, progress.xpSource)
    }

    @Test
    fun halfReputationMeansSlowTrack() {
        val progress = pathfinder.progress(SessionFactory.session(reputation = 2.0), CharacterSettings())
        assertEquals(Track.Slow, progress.track)
        assertEquals(2.0, progress.xp)
    }

    @Test
    fun bonusReputationIsStillNormal() {
        val progress = pathfinder.progress(SessionFactory.session(reputation = 6.0), CharacterSettings())
        assertEquals(Track.Normal, progress.track)
    }

    @Test
    fun slowBountyEarnsHalfAnXP() {
        val bounty = SessionFactory.session(
            title = "Pathfinder Bounty #19", summary = "A Pathfinder Bounty designed for 1st-level characters",
            reputation = 0.5
        )
        assertEquals(0.5, pathfinder.progress(bounty, CharacterSettings()).xp)
    }

    @Test
    fun ambiguousReputationFallsBackToTheCharacterDefault() {
        val session = SessionFactory.session(reputation = 3.0)
        val progress = pathfinder.progress(session, CharacterSettings(defaultTrack = Track.Slow))
        assertEquals(Track.Slow, progress.track)
        assertEquals(TrackSource.CharacterDefault, progress.trackSource)
    }

    @Test
    fun overrideWins() {
        val session = SessionFactory.session(reputation = 4.0)
        val override = SessionOverride(track = Track.Slow)
        val settings = CharacterSettings(overrides = mapOf(session.keyWithinCharacter to override))
        val progress = pathfinder.progress(session, settings)
        assertEquals(Track.Slow, progress.track)
        assertEquals(TrackSource.Override, progress.trackSource)
    }

    @Test
    fun xpOverrideWins() {
        val session = SessionFactory.session()
        val settings = CharacterSettings(overrides = mapOf(session.keyWithinCharacter to SessionOverride(xp = 3.0)))
        val progress = pathfinder.progress(session, settings)
        assertEquals(3.0, progress.xp)
        assertEquals(XPSource.Override, progress.xpSource)
    }

    @Test
    fun starfinderBeforeSlowTrackIsAlwaysNormal() {
        val session = starfinderSession(on = "2026-04-25T08:00:00Z")
        val progress = starfinder.progress(session, CharacterSettings(defaultTrack = Track.Slow))
        assertEquals(Track.Normal, progress.track)
        assertEquals(TrackSource.CampaignRule, progress.trackSource)
    }

    @Test
    fun starfinderAfterSlowTrackUsesTheDefault() {
        val session = starfinderSession(on = "2026-10-03T08:00:00Z")
        val progress = starfinder.progress(session, CharacterSettings(defaultTrack = Track.Slow))
        assertEquals(Track.Slow, progress.track)
        assertEquals(TrackSource.CharacterDefault, progress.trackSource)
        assertEquals(2.0, progress.xp)
    }

    @Test
    fun everyStarfinderSecondEditionAdventureIsFourXP() {
        val freeRPGDay = SessionFactory.session(
            title = "Starfinder Free RPG Day", summary = "Launch into Second Edition!",
            points = SessionPoints(achievementPoints = 2.0, gmCredits = 0.0, campaign = Campaign.Starfinder2),
            reputation = null
        )
        val progress = starfinder.progress(freeRPGDay, CharacterSettings())
        assertEquals(4.0, progress.xp)
        assertEquals(XPSource.Rules, progress.xpSource)
    }

    @Test
    fun estimatesXPFromAchievementPoints() {
        val cases = listOf(
            Triple(6.0, false, 4.0), Triple(12.0, true, 4.0), Triple(8.0, false, 4.0),
            Triple(24.0, false, 12.0), Triple(2.0, false, 2.0), Triple(0.0, false, 0.0)
        )
        for ((acp, isGameMaster, xp) in cases) {
            val points = SessionPoints(achievementPoints = acp, gmCredits = 0.0, campaign = Campaign.Pathfinder2)
            assertEquals(xp, pathfinder.estimatedXP(points, isGameMaster), "acp $acp, GM $isGameMaster")
        }
    }

    @Test
    fun unknownKindsUseTheEstimate() {
        val session = SessionFactory.session(
            title = "Pathfinder Sample Box", summary = "Take the first step",
            points = SessionPoints(achievementPoints = 12.0, gmCredits = 1.0, campaign = Campaign.Pathfinder2)
        )
        val progress = pathfinder.progress(session, CharacterSettings())
        assertEquals(XPSource.Estimated, progress.xpSource)
        assertEquals(4.0, progress.xp)
    }

    @Test
    fun anAbsurdAmountOfXPGivesTheHighestLevelNotAWrappedOne() {
        val highest = pathfinder.rules.maximumLevel
        assertEquals(highest, pathfinder.level(1e12).level)
        assertEquals(highest, pathfinder.level(Double.MAX_VALUE, startingLevel = 3).level)
        assertEquals(highest, pathfinder.level(Double.POSITIVE_INFINITY).level)
    }

    @Test
    fun levels() {
        val cases = listOf(
            Triple(0.0, 1, 0.0), Triple(11.5, 1, 11.5), Triple(12.0, 2, 0.0), Triple(30.0, 3, 6.0),
            Triple(1000.0, 20, 772.0)
        )
        for ((xp, level, intoLevel) in cases) {
            val result = pathfinder.level(xp)
            assertEquals(level, result.level, "xp $xp")
            assertEquals(intoLevel, result.xpIntoLevel, "xp $xp")
        }
    }

    @Test
    fun firstEditionLevelsEveryThreeXP() {
        assertEquals(3, ProgressCalculator(Campaign.Pathfinder1).level(7.0).level)
    }

    private fun starfinderSession(on: String): PlayedSession = SessionFactory.session(
        title = "Starfinder Society Scenario #1-05",
        summary = "A Starfinder Society Scenario designed for 1st- through 2nd-level characters",
        points = SessionPoints(achievementPoints = 6.0, gmCredits = 0.0, campaign = Campaign.Starfinder2),
        reputation = null, date = Instant.parse(on)
    )
}
