package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A player can rename a character on paizo.com, which renames it in every session row too: the user's corrections
 * must still find their sessions.
 */
class SessionOverrideTest {
    private val renamed = SessionFactory.session(characterName = "Al3x Nozama")

    @Test
    fun aSessionsKeyLeavesOutTheCharactersName() {
        assertEquals("1234#1", renamed.keyWithinCharacter)
    }

    @Test
    fun findsACorrectionSavedUnderTheSessionsKey() {
        val settings = CharacterSettings(overrides = mapOf("1234#1" to SessionOverride(track = Track.Slow)))
        assertEquals(Track.Slow, settings.overrideFor(renamed)?.track)
    }

    @Test
    fun findsACorrectionSavedUnderTheCharactersOldName() {
        val settings = CharacterSettings(overrides = mapOf("1234#1#PF Coop 333" to SessionOverride(track = Track.Slow)))
        assertEquals(Track.Slow, settings.overrideFor(renamed)?.track)
        val progress = ProgressCalculator(Campaign.Pathfinder2).progress(renamed, settings)
        assertEquals(TrackSource.Override, progress.trackSource)
    }

    @Test
    fun ignoresAnotherSessionsCorrection() {
        val other = SessionOverride(track = Track.Slow)
        val settings = CharacterSettings(overrides = mapOf("1234#12#PF Coop 333" to other))
        assertNull(settings.overrideFor(renamed))
    }

    @Test
    fun olderNamesGiveTheSameCorrectionEveryTime() {
        val settings = CharacterSettings(
            overrides = mapOf(
                "1234#1#Zed" to SessionOverride(track = Track.Normal),
                "1234#1#PF Coop 333" to SessionOverride(track = Track.Slow)
            )
        )
        assertEquals(Track.Slow, settings.overrideFor(renamed)?.track)
    }

    @Test
    fun aCorrectionUnderTheSessionsKeyWinsOverAnOlderName() {
        val settings = CharacterSettings(
            overrides = mapOf(
                "1234#1" to SessionOverride(track = Track.Normal),
                "1234#1#PF Coop 333" to SessionOverride(track = Track.Slow)
            )
        )
        assertEquals(Track.Normal, settings.overrideFor(renamed)?.track)
    }

    @Test
    fun aCorrectionMadeOnAnOlderVersionWins() {
        // Both keys are written alike, so a difference means the ID's was changed since: it wins.
        val settings = CharacterSettings(
            overrides = mapOf(
                "1234#1" to SessionOverride(track = Track.Normal),
                renamed.id to SessionOverride(track = Track.Slow)
            )
        )
        assertEquals(Track.Slow, settings.overrideFor(renamed)?.track)
    }

    @Test
    fun savingACorrectionKeepsItWhereAnOlderVersionLooks() {
        val before = CharacterSettings(overrides = mapOf("1234#1#PF Coop 333" to SessionOverride(track = Track.Slow)))
        val settings = before.withOverride(SessionOverride(track = Track.Normal), renamed)
        assertEquals(Track.Normal, settings.overrides["1234#1"]?.track)
        assertEquals(Track.Normal, settings.overrides[renamed.id]?.track)
        assertEquals(Track.Normal, settings.overrideFor(renamed)?.track)
    }

    @Test
    fun savingNoCorrectionRemovesIt() {
        val saved = CharacterSettings().withOverride(SessionOverride(track = Track.Slow), renamed)
        assertTrue(saved.overrides.isNotEmpty())
        assertTrue(saved.withOverride(null, renamed).overrides.isEmpty())
    }
}
