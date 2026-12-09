package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The repeat rule (R2.12). The Swift suite of this name builds a roster, which comes with the roster package, so its
 * nine tests wait there (`port-notes.tsv`); these tests of this port's own run the same cases on a character's
 * sessions through `ProgressCalculator.history`, and have names of their own.
 */
class DuplicateCreditTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    /** A session a day after the last, played unless it says GM. */
    private fun session(title: String, day: Int, isGameMaster: Boolean = false): PlayedSession =
        SessionFactory.session(
            title = title,
            points = SessionPoints(4.0, if (isGameMaster) 1.0 else 0.0, Campaign.Pathfinder2),
            date = SessionFactory.defaultDate.plusSeconds(day * 86_400L), sessionNumber = day
        )

    private fun history(vararg sessions: PlayedSession, settings: CharacterSettings = CharacterSettings()) =
        pathfinder.history(sessions.toList(), settings)

    private fun on(day: Int, history: List<SessionProgress>): SessionProgress =
        assertNotNull(history.firstOrNull { it.session.sessionNumber == day && it.isReported })

    @Test
    fun aGMCreditAfterPlayingIsMarkedWithTheSessionThatCounts() {
        val history = history(
            session("#6-08: Sample Wheels", day = 1), session("#6-10: Sample Whispers", day = 2),
            session("#6-08: Sample Wheels", day = 3, isGameMaster = true)
        )
        val first = on(1, history)
        val repeated = on(3, history)
        assertTrue(first.counts && on(2, history).counts)
        assertEquals(DuplicateCredit(earlierSessionID = first.id, earlierDate = first.date), repeated.duplicate)
        assertTrue(repeated.xpLost == repeated.xp && repeated.xp == 4.0)
        assertEquals(8.0, repeated.totalXP)
    }

    @Test
    fun playingAfterAGMCreditIsMarkedWhateverWayTheFirstCopyWasEarned() {
        val history = history(
            session("#6-03: Sample Title", day = 1, isGameMaster = true),
            session("#6-03: Sample Title - [Sample Con] PFS #6-03: Sample Title", day = 2)
        )
        assertTrue(on(1, history).counts)
        assertFalse(on(2, history).counts)
        assertEquals(4.0, history.first().totalXP)
    }

    @Test
    fun anIntroAndABountyCountOnce() {
        val intro = "Intro to the Year of Samples—Sample Start"
        val history = history(
            session(intro, day = 1, isGameMaster = true), session(intro, day = 2, isGameMaster = true),
            session(intro, day = 3, isGameMaster = true),
            session("Pathfinder Bounty #21: Sample Hound", day = 4),
            session("Pathfinder Bounty #21: Sample Hound", day = 5)
        )
        assertEquals(listOf(true, false, false, true, false), (1..5).map { on(it, history).counts })
    }

    @Test
    fun aNumberedAndAnUnnumberedTitleAreOneAdventureForRepeats() {
        val history = history(
            session("Pathfinder Quest (Series 2) #19: The Sample Moonlight Feast", day = 1),
            session("The Sample Moonlight Feast", day = 2, isGameMaster = true)
        )
        assertFalse(on(2, history).counts)
    }

    @Test
    fun differentAdventuresAreNoRepeats() {
        val history = history(session("#6-08: Sample Wheels", day = 1), session("#6-09: Sample Tides", day = 2))
        assertTrue(history.all { it.counts })
    }

    @Test
    fun markingPutsADatedCopyAheadOfAnUndatedOne() {
        val undated = SessionFactory.session(
            title = "#6-08: Sample Wheels", date = null, sessionNumber = 2, eventCode = ""
        )
        val history = history(session("#6-08: Sample Wheels", day = 1), undated)
        val dated = on(1, history)
        assertTrue(dated.counts)
        assertEquals(dated.id, on(2, history).duplicate?.earlierSessionID)
    }

    @Test
    fun aRepeatWithNoXPIsMarkedAsNotCounted() {
        val homebrew = { day: Int ->
            SessionFactory.session(
                title = "A Homebrew Evening", summary = "",
                points = SessionPoints(0.0, 0.0, Campaign.Pathfinder2),
                date = SessionFactory.defaultDate.plusSeconds(day * 86_400L), sessionNumber = day
            )
        }
        val repeated = on(2, history(homebrew(1), homebrew(2)))
        assertTrue(repeated.xp == 0.0 && !repeated.counts)
        assertTrue(SessionCaption.text(repeated, showsReputation = false).endsWith("0 XP (not counted)"))
    }

    @Test
    fun aReplayCoversARepeatAndItCountsAgain() {
        val sessions = arrayOf(session("#6-08: Sample Wheels", day = 1), session("#6-08: Sample Wheels", day = 2))
        val replays = mapOf(sessions[1].keyWithinCharacter to true)
        val settings = CharacterSettings(wealth = CharacterWealth(replays = replays))
        val repeated = on(2, history(*sessions, settings = settings))
        assertTrue(repeated.duplicate != null && repeated.isReplayed && repeated.counts)
        assertEquals(8.0, repeated.totalXP)
    }

    @Test
    fun theRepeatWordsNameTheEarlierDayAndWhatAReplayDoes() {
        val duplicate = DuplicateCredit("1234#1#Sample Hero", SessionDate(day = null))
        assertEquals("Already played an undated session · needs a Replay", DuplicateText.caption(duplicate, false))
        assertEquals("Replay of an undated session", DuplicateText.caption(duplicate, true))
        assertTrue(DuplicateText.explanation(duplicate, false).contains("contact Paizo"))
        assertTrue(DuplicateText.explanation(duplicate, true).contains("A Replay covers this session"))
    }

    @Test
    fun theWarningNamesTheSessionThatHasTheAdventure() {
        val earlier = on(1, history(session("#6-08: Sample Wheels", day = 1)))
        val warning = DuplicateText.alreadyEarned(earlier)
        assertTrue(warning.startsWith("paizo.com already lists #6-08: Sample Wheels for this character (played "))
        assertTrue(DuplicateText.alreadyEarned(earlier.copy(session = earlier.session.copy(unreportedID = "a")))
            .startsWith("This character already has a chronicle sheet of #6-08: Sample Wheels (played "))
        val gameMaster = session("#6-09: Sample Tides", day = 2, isGameMaster = true)
        assertTrue(DuplicateText.alreadyEarned(on(2, history(gameMaster))).contains("(GM credit, "))
    }
}
