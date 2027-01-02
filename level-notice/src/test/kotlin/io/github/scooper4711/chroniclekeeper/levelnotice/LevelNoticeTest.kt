package io.github.scooper4711.chroniclekeeper.levelnotice

import io.github.scooper4711.chroniclekeeper.adventures.AdventureRow
import io.github.scooper4711.chroniclekeeper.adventures.LevelTable
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the notice about new levels lists (#152), from a table of made-up adventures. Ported from the Swift's suite. */
class LevelNoticeTest {
    private val table = LevelTable(
        (1..4).map { AdventureRow("PFS2", "PFS2 9-0$it: For Third Level", 3, 3) } +
            AdventureRow("PFS2", "PFS2 9-07: For Seventh Level", 7, 10)
    )
    private val who = CharacterSummary(NUMBER, Campaign.Pathfinder2, "Sample Hero", emptyList(), emptyList())

    /** An adventure whose levels only the table knows. */
    private fun unknown(number: Int, day: Int): PlayedSession = session("#9-0$number", day, summary = "")

    private fun known(number: Int, day: Int): PlayedSession =
        session("#8-0$number", day, "designed for 1st- through 4th-level characters")

    private fun session(code: String, day: Int, summary: String): PlayedSession = PlayedSession(
        PlayedSessionFields(
            date = Instant.ofEpochSecond(1_780_000_000L + day * 86_400L),
            adventure = AdventureReference(productID = "product $code", title = "$code: A Scenario", summary = summary),
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 0.0, campaign = Campaign.Pathfinder2),
            eventCode = code,
            sessionNumber = 1,
            playerNumber = NUMBER,
            characterName = "Sample Hero",
            reputation = 4.0
        )
    )

    private fun notice(
        sessions: List<PlayedSession>,
        settings: CharacterSettings = CharacterSettings()
    ): LevelNotice {
        val (before, now) = listOf(LevelTable.empty, table).map {
            CharacterRoster(listOf(who), sessions, mapOf(NUMBER to settings), it)
        }
        return LevelNotice.between(before, now)
    }

    private fun marked(played: PlayedSession, pregen: Int, timing: String? = null) = CharacterSettings(
        wealth = CharacterWealth(
            pregenLevels = mapOf(played.keyWithinCharacter to pregen),
            creditTimings = timing?.let { mapOf(played.keyWithinCharacter to it) }.orEmpty()
        )
    )

    private val LevelNotice.sessions: List<SessionChange>
        get() = characters.flatMap { it.sessions }

    private val LevelNotice.explanations: List<String>
        get() = sessions.map(LevelNoticeText::explanation)

    @Test
    fun aSessionThatWaitsNowIsListedWithWhatItDoes() {
        val notice = notice(listOf(unknown(1, day = 1), known(1, day = 2)))
        val character = notice.characters.single()
        assertEquals("Sample Hero" to "now 4 XP less", character.name to character.total)
        assertEquals(listOf<LevelEffect>(LevelEffect.Waits(3)), character.sessions.map { it.effect })
        assertEquals(listOf("Held until level 3"), notice.explanations)
        assertEquals(listOf("#9-01: A Scenario (3)"), character.sessions.map { it.title })
        assertEquals("Some XP Is Now Waiting", LevelNoticeText.title(notice))
        assertTrue("XP waits until" in LevelNoticeText.introduction(notice))
        assertEquals(2, LevelNoticeText.advice(notice).size)
    }

    @Test
    fun aLostLevelIsNamed() {
        val notice = notice(listOf(unknown(1, day = 1), known(1, day = 2), known(2, day = 3)))
        assertEquals(listOf<String?>("now level 1 instead of 2"), notice.characters.map { it.total })
    }

    @Test
    fun aSessionThePlayerLetsCountIsNotListed() {
        val played = unknown(1, day = 1)
        val counted = CharacterWealth(creditTimings = mapOf(played.keyWithinCharacter to "whenPlayed"))
        assertTrue(notice(listOf(played), CharacterSettings(wealth = counted)).isEmpty)
    }

    /** Held, and applied since: the character has the same XP, so there is nothing to tell. */
    @Test
    fun aSessionThatHasAppliedSinceIsNotListed() {
        val enough = (1..6).map { known(it, day = it + 1) }
        assertTrue(notice(listOf(unknown(1, day = 1)) + enough).isEmpty)
    }

    /**
     * Four held Chronicles for 3rd level apply at 3rd level; the last would take the character past it, so its XP is
     * lost without waiting (Maud).
     */
    @Test
    fun xpLostToTheHighestLevelIsListedToo() {
        val enough = (1..6).map { known(it, day = it + 4) }
        val notice = notice((1..4).map { unknown(it, day = it) } + enough)
        assertEquals(listOf<String?>("now level 3 instead of 4"), notice.characters.map { it.total })
        assertEquals(listOf("#9-04: A Scenario (3)"), notice.sessions.map { it.title })
        assertEquals(
            listOf("4 XP no longer counts: this adventure can't take a character above its levels."),
            notice.explanations
        )
        assertEquals("Some XP Counts Differently", LevelNoticeText.title(notice))
        assertFalse("waits" in LevelNoticeText.introduction(notice))
        assertEquals(1, LevelNoticeText.advice(notice).size)
    }

    /**
     * The first in line waits for level 5 and holds the other back, so the character is past level 3 when that one
     * comes: all of its XP is lost.
     */
    @Test
    fun xpLostAboveTheLevelsAlreadyIsListedToo() {
        val first = session("#7-01", day = 1, summary = "designed for 5th- through 8th-level characters")
        val enough = (1..9).map { known(it, day = it + 4) }
        val settings =
            CharacterSettings(overrides = mapOf(enough[0].keyWithinCharacter to SessionOverride(xp = 24.0)))
        val notice = notice(listOf(first, unknown(1, day = 2)) + enough, settings)
        assertEquals(listOf<LevelEffect>(LevelEffect.Loses(4.0)), notice.sessions.map { it.effect })
    }

    /** A pregen's level the adventure turns out not to have: the mark waited for level 5, and now does nothing. */
    @Test
    fun aPregenMarkOutsideTheLevelsIsNamed() {
        val played = unknown(1, day = 1)
        val notice = notice(listOf(played), marked(played, pregen = 5, timing = "held"))
        assertEquals(
            listOf(
                "Marked as a level 5 pregen, but this adventure is for level 3, so the mark no longer counts. " +
                    "You can choose another under Played As."
            ),
            notice.explanations
        )
    }

    /** No pregen fits levels 7 to 10, so the session's page has no Played As and the notice sends nobody there. */
    @Test
    fun whereNoPregenFitsPlayedAsIsNotNamed() {
        val played = unknown(7, day = 1)
        val advice = LevelNoticeText.advice(notice(listOf(played)))
        assertEquals(listOf(false), advice.map { "Played As" in it })
        assertEquals(
            listOf(
                "Marked as a level 5 pregen, but this adventure is for levels 7\u201310, so the mark no longer " +
                    "counts. Held until level 7."
            ),
            notice(listOf(played), marked(played, pregen = 5)).explanations
        )
    }

    /** At 1st level a pregen's Chronicle applied at once; without the mark, the session's own levels hold it. */
    @Test
    fun aDroppedMarkThatLeavesTheXPWaitingSaysSo() {
        val played = unknown(1, day = 1)
        val notice = notice(listOf(played), marked(played, pregen = 5))
        assertTrue(notice.hasWaitingXP)
        assertEquals(listOf<String?>("now 4 XP less"), notice.characters.map { it.total })
        assertTrue(notice.explanations.single().endsWith(" Held until level 3."))
    }

    /** The mark held its XP before, and without it the session counts: more XP, and it says which way. */
    @Test
    fun moreXPIsToldAsMore() {
        val played = unknown(1, day = 5)
        val notice = notice(listOf(played), marked(played, pregen = 5).copy(startingLevel = 3))
        assertEquals(listOf<String?>("now 4 XP more"), notice.characters.map { it.total })
    }

    @Test
    fun nothingChangesWhereTheLevelsWereKnown() {
        assertTrue(notice(listOf(known(1, day = 1), known(2, day = 2))).isEmpty)
    }

    /** The port's own: an effect the Swift's suite reaches through no session of its own. */
    @Test
    fun xpGainedIsToldAsGained() {
        val gained = SessionChange("1", "A Scenario", LevelEffect.Gains(4.0), offersPregens = true)
        assertEquals("4 XP more counts now", LevelNoticeText.explanation(gained))
        assertFalse(gained.waitsNow)
    }

    private companion object {
        const val NUMBER = "123456-2001"
    }
}
