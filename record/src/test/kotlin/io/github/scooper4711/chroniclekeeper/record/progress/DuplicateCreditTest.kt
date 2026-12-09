package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.progress
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.record
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.session
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The repeat rule (R2.12), through a roster as the Swift suite of this name does. `theDemoShowsADuplicate` waits for
 * the demo account (`port-notes.tsv`). The tests below the Swift ones are this port's own.
 */
class DuplicateCreditTest {
    @Test
    fun aGMCreditAfterPlayingIsADuplicate() {
        val record = record(
            listOf(
                session("#6-08: Sample Wheels", day = 1), session("#6-10: Sample Whispers", day = 2),
                session("#6-08: Sample Wheels", day = 3, isGameMaster = true)
            )
        )
        val first = assertNotNull(progress(1, record))
        val repeated = assertNotNull(progress(3, record))
        assertTrue(first.counts && progress(2, record)?.counts == true)
        assertEquals(DuplicateCredit(earlierSessionID = first.id, earlierDate = first.date), repeated.duplicate)
        assertTrue(repeated.xpLost == repeated.xp && repeated.xp == 4.0)
        assertEquals(8.0, repeated.totalXP)
        assertEquals(8.0, record.level.xp)
    }

    /** GM credit first, then played. The first copy counts, whichever way it was earned. */
    @Test
    fun playingAfterAGMCreditIsADuplicate() {
        val record = record(
            listOf(
                session("#6-03: Sample Title", day = 1, isGameMaster = true),
                session("#6-03: Sample Title - [Sample Con] PFS #6-03: Sample Title", day = 2)
            )
        )
        assertEquals(true, progress(1, record)?.counts)
        assertEquals(false, progress(2, record)?.counts)
        assertEquals(4.0, record.level.xp)
    }

    /** Three GM credits for the same intro: intros are held to the rule too, so only the first counts. */
    @Test
    fun anIntroCountsOnce() {
        val intro = "Intro to the Year of Samples\u2014Sample Start"
        val record = record((1..3).map { session(intro, day = it, isGameMaster = true) })
        assertEquals(listOf(3, 2, 1), record.sessions.map { it.session.sessionNumber })
        assertEquals(listOf(false, false, true), record.sessions.map { it.counts })
    }

    /** The Repeatable tag lets a player replay with another character, not earn the Chronicle twice. */
    @Test
    fun aBountyCountsOnce() {
        val bounty = "Pathfinder Bounty #21: Sample Hound"
        val record = record(listOf(session(bounty, day = 1), session(bounty, day = 2)))
        assertEquals(false, progress(2, record)?.counts)
    }

    /** A title with its number and one without are the same adventure, as "Who can play...?" matches them. */
    @Test
    fun aNumberedAndAnUnnumberedTitleAreOneAdventure() {
        val record = record(
            listOf(
                session("Pathfinder Quest (Series 2) #19: The Sample Moonlight Feast", day = 1),
                session("The Sample Moonlight Feast", day = 2, isGameMaster = true)
            )
        )
        assertEquals(false, progress(2, record)?.counts)
    }

    /** An undated session sorts as the oldest for want of a date; the dated copy is still the one that counts. */
    @Test
    fun aDatedCopyCountsAheadOfAnUndatedOne() {
        val undated = SessionFactory.session(
            title = "#6-08: Sample Wheels", date = null, sessionNumber = 2, eventCode = ""
        )
        val record = record(listOf(session("#6-08: Sample Wheels", day = 1), undated))
        val dated = assertNotNull(progress(1, record))
        assertTrue(dated.counts)
        assertEquals(dated.id, progress(2, record)?.duplicate?.earlierSessionID)
    }

    /** A repeat whose XP is 0 still says it doesn't count. */
    @Test
    fun aRepeatWithNoXPSaysItIsNotCounted() {
        val homebrew = { day: Int ->
            SessionFactory.session(
                title = "A Homebrew Evening", summary = "",
                points = SessionPoints(0.0, 0.0, Campaign.Pathfinder2),
                date = SessionFactory.defaultDate.plusSeconds(day * 86_400L), sessionNumber = day
            )
        }
        val repeated = assertNotNull(progress(2, record(listOf(homebrew(1), homebrew(2)))))
        assertTrue(repeated.xp == 0.0 && !repeated.counts)
        assertTrue(SessionCaption.text(repeated, showsReputation = false).endsWith("0 XP (not counted)"))
    }

    @Test
    fun differentAdventuresAndOtherCharactersAreNoDuplicates() {
        val other = SessionFactory.session(
            title = "#6-08: Sample Wheels", sessionNumber = 9, characterName = "Sample Friend",
            playerNumber = UnreportedFactory.FRIEND
        )
        val roster = CharacterRoster(
            UnreportedFactory.characters,
            listOf(session("#6-08: Sample Wheels", day = 1), session("#6-09: Sample Tides", day = 2), other)
        )
        assertTrue(roster.characters.all { character -> character.sessions.all { it.counts } })
    }

    /** An unreported sheet of an adventure paizo.com already lists for the character: the reported one counts. */
    @Test
    fun anUnreportedSheetOfAnAdventureAlreadyCreditedIsADuplicate() {
        val settings = UnreportedFactory.settings(mapOf("a" to UnreportedFactory.reading(code = "6-08")))
        val record = record(listOf(session("#6-08: Sample Wheels", day = 1)), settings)
        val sheet = assertNotNull(record.sessions.firstOrNull { !it.isReported })
        assertEquals(progress(1, record)?.id, sheet.duplicate?.earlierSessionID)
        assertEquals(4.0, record.level.xp)
    }

    @Test
    fun aReplayCoversARepeatAndItCountsAgain() {
        val sessions = listOf(session("#6-08: Sample Wheels", day = 1), session("#6-08: Sample Wheels", day = 2))
        val replays = mapOf(sessions[1].keyWithinCharacter to true)
        val settings = CharacterSettings(wealth = CharacterWealth(replays = replays))
        val repeated = assertNotNull(progress(2, record(sessions, settings)))
        assertTrue(repeated.duplicate != null && repeated.isReplayed && repeated.counts)
        assertEquals(8.0, repeated.totalXP)
    }

    @Test
    fun theRepeatWordsNameTheEarlierDayAndWhatAReplayDoes() {
        val duplicate = DuplicateCredit("1234#1#Sample Hero", SessionDate(day = null))
        assertEquals("Already played an undated session \u00B7 needs a Replay", DuplicateText.caption(duplicate, false))
        assertEquals("Replay of an undated session", DuplicateText.caption(duplicate, true))
        assertTrue(DuplicateText.explanation(duplicate, false).contains("contact Paizo"))
        assertTrue(DuplicateText.explanation(duplicate, true).contains("A Replay covers this session"))
    }

    @Test
    fun theWarningNamesTheSessionThatHasTheAdventure() {
        val earlier = assertNotNull(progress(1, record(listOf(session("#6-08: Sample Wheels", day = 1)))))
        val warning = DuplicateText.alreadyEarned(earlier)
        assertTrue(warning.startsWith("paizo.com already lists #6-08: Sample Wheels for this character (played "))
        assertTrue(
            DuplicateText.alreadyEarned(earlier.copy(session = earlier.session.copy(unreportedID = "a")))
                .startsWith("This character already has a chronicle sheet of #6-08: Sample Wheels (played ")
        )
        val gameMaster = session("#6-09: Sample Tides", day = 2, isGameMaster = true)
        val gameMastered = assertNotNull(progress(2, record(listOf(gameMaster))))
        assertTrue(DuplicateText.alreadyEarned(gameMastered).contains("(GM credit, "))
        assertFalse(DuplicateText.alreadyEarned(gameMastered).contains("(played "))
    }
}
