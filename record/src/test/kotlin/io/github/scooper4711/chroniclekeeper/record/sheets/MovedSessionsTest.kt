package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Finding a session paizo.com moved to another character (#55), without the store the Swift tests use. */
class MovedSessionsTest {
    private val key = "777#2"

    private val moved: PlayedSession =
        UnreportedFactory.friendsSession("#6-05: Sample Ashes", eventCode = "777")

    private fun characters(
        settings: CharacterSettings,
        listed: List<PlayedSession> = listOf(moved)
    ): List<CharacterRecord> {
        val roster = CharacterRoster(
            UnreportedFactory.characters, listOf(SessionFactory.session()) + listed,
            mapOf(UnreportedFactory.HERO to settings)
        )
        return roster.characters
    }

    @Test
    fun aKeyTheCharacterKeptSomethingForAndNoLongerListsFindsItsNewOwner() {
        val wealth = CharacterWealth(earned = mapOf(key to 900L))
        val found = MovedSessions.find(characters(CharacterSettings(wealth = wealth)))
        assertEquals(listOf(MovedSession(key, UnreportedFactory.HERO, moved, UnreportedFactory.FRIEND)), found)
    }

    @Test
    fun aSheetACorrectionAndAReplayCountAsSomethingKept() {
        val sheet = CharacterWealth(sheetReadings = mapOf(key to SheetReading()))
        val correction = CharacterSettings(overrides = mapOf(key to SessionOverride(track = Track.Slow)))
        val replay = CharacterWealth(replays = mapOf(key to true))
        for (settings in listOf(CharacterSettings(wealth = sheet), correction, CharacterSettings(wealth = replay))) {
            assertEquals(1, MovedSessions.find(characters(settings)).size)
        }
    }

    @Test
    fun aSessionTheCharacterStillListsOrNobodyListsMovesNothing() {
        val own = CharacterWealth(earned = mapOf("1234#1" to 500L))
        assertTrue(MovedSessions.find(characters(CharacterSettings(wealth = own))).isEmpty())
        val nobodys = CharacterWealth(earned = mapOf("555#9" to 500L))
        assertTrue(MovedSessions.find(characters(CharacterSettings(wealth = nobodys))).isEmpty())
    }

    @Test
    fun aKeptSheetAheadOfItsReportIsNotAReportedSession() {
        val ahead = CharacterWealth(sheetReadings = mapOf("unreported/a" to SheetReading()))
        assertTrue(MovedSessions.find(characters(CharacterSettings(wealth = ahead))).isEmpty())
    }

    /**
     * The friend lists a session in the same event with no number, at "777#0", which the hero's data for a long
     * number was filed under in 0.1.2 and earlier: that key names no one session (Apple #116).
     */
    @Test
    fun noMovedSessionGoesByAKeyAtZero() {
        val friendsAtZero =
            UnreportedFactory.friendsSession("#6-07: Sample Friend's", eventCode = "777", sessionNumber = 0)
        val wealth = CharacterWealth(earned = mapOf("777#0" to 900L))
        assertTrue(MovedSessions.find(characters(CharacterSettings(wealth = wealth), listOf(friendsAtZero))).isEmpty())
    }

    @Test
    fun keysAreFoundInOrder() {
        val earlier = UnreportedFactory.friendsSession("#6-06: Sample Quest", eventCode = "666")
        val wealth = CharacterWealth(earned = mapOf(key to 1L, "666#2" to 2L, "1234#1" to 3L))
        val found = MovedSessions.find(characters(CharacterSettings(wealth = wealth), listOf(moved, earlier)))
        assertEquals(listOf("666#2", key), found.map { it.key })
        val sessionKeys = found.map { it.session.keyWithinCharacter }
        assertEquals(listOf(earlier, moved).map(PlayedSession::keyWithinCharacter), sessionKeys)
    }
}
