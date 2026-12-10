package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.progress
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.record
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.session
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger
import io.github.scooper4711.chroniclekeeper.record.wealth.adopt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Replays (R2.12, R5.12): a repeat a Replay covers counts normally, one Replay per session. The Swift suite's
 * `replaysMergePerSession` is left out (`port-notes.tsv`), and `useAndRemoveAReplay` waits for the store.
 */
class ReplayTest {
    private val wheels = "#6-08: Sample Wheels"

    private fun settings(replaying: List<Int>, sessions: List<PlayedSession>): CharacterSettings {
        val covered = sessions.filter { replaying.contains(it.sessionNumber) }
        val replays = covered.associate { it.keyWithinCharacter to true }
        return CharacterSettings(wealth = CharacterWealth(replays = replays))
    }

    @Test
    fun aReplayMakesARepeatCount() {
        val sessions = listOf(session(wheels, day = 1), session(wheels, day = 2, isGameMaster = true))
        val record = record(sessions, settings(listOf(2), sessions))
        val replayed = assertNotNull(progress(2, record))
        assertTrue(replayed.duplicate != null && replayed.isReplayed && replayed.counts)
        assertEquals(0.0, replayed.xpLost)
        assertEquals(8.0, record.level.xp)
    }

    /** Three credits for one adventure need two Replays; one Replay leaves one repeat. */
    @Test
    fun oneReplayCoversOneSession() {
        val intro = "Intro to the Year of Samples\u2014Sample Start"
        val sessions = (1..3).map { session(intro, day = it, isGameMaster = true) }
        val record = record(sessions, settings(listOf(2), sessions))
        assertEquals(listOf(3, 2, 1), record.sessions.map { it.session.sessionNumber })
        assertEquals(listOf(false, true, true), record.sessions.map { it.counts })
        assertEquals(listOf(false, true, false), record.sessions.map { it.isReplayed })
        assertEquals(8.0, record.level.xp)
    }

    @Test
    fun aReplayOnASessionThatIsNoRepeatChangesNothing() {
        val sessions = listOf(session(wheels, day = 1))
        val record = record(sessions, settings(listOf(1), sessions))
        val first = assertNotNull(record.sessions.firstOrNull())
        assertTrue(first.duplicate == null && !first.isReplayed && first.counts)
    }

    @Test
    fun onlyARepeatNoReplayCoversLocksItsLedgerGroup() {
        val sessions = listOf(session(wheels, day = 1), session(wheels, day = 2))
        val locked = WealthLedger(record(sessions)).groups.map { it.isLocked }
        assertEquals(listOf(false, false, true), locked)
        val replayed = record(sessions, settings(listOf(2), sessions))
        assertTrue(WealthLedger(replayed).groups.all { !it.isLocked })
    }

    /**
     * Saved with the ledger. Unlike the Swift, which leaves an empty `replays` out of the file, the port saves it
     * as an empty object, as its golden files show.
     */
    @Test
    fun replaysAreKeptWithTheLedgerAndLeftOutWhileEmpty() {
        val serializer = CharacterWealth.serializer()
        val empty = SavedFormat.json.encodeToString(serializer, CharacterWealth())
        assertTrue(Regex("\"replays\"\\s*:\\s*\\{\\s*}").containsMatchIn(empty), empty)
        assertEquals(emptyMap(), SavedFormat.json.decodeFromString(serializer, empty).replays)
        val wealth = CharacterWealth(replays = mapOf("1234#2" to true))
        val saved = SavedFormat.json.encodeToString(serializer, wealth)
        assertTrue(saved.contains("\"1234#2\""), saved)
        assertEquals(mapOf("1234#2" to true), SavedFormat.json.decodeFromString(serializer, saved).replays)
        assertFalse(saved == empty)
    }

    /** An unreported sheet's Replay follows it to the session paizo.com reports for it (R1.15). */
    @Test
    fun aReplayFollowsAnUnreportedSheetToItsSession() {
        val start = UnreportedFactory.settings(mapOf("a" to UnreportedFactory.reading()))
        val key = UnreportedSheet.key("a")
        val marked = start.copy(wealth = start.wealth.copy(replays = mapOf(key to true)))
        val reported = SessionFactory.session(title = "#6-05: Sample Scenario 5", sessionNumber = 2)
        val adopted = marked.adopt(key, reported, pendingFile = "")
        assertEquals(mapOf(reported.keyWithinCharacter to true), adopted.wealth.replays)
    }
}
