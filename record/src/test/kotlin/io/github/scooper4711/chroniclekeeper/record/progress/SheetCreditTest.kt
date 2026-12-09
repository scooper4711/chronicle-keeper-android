package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** A chronicle sheet's XP as a source for its session's XP and track (R2.11), and where its reading is kept. */
class SheetCreditTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    private fun settings(sheetXP: Double?, session: PlayedSession): CharacterSettings {
        val reading = SheetReading(xp = sheetXP)
        val wealth = CharacterWealth(sheetReadings = mapOf(session.keyWithinCharacter to reading))
        return CharacterSettings(wealth = wealth)
    }

    @Test
    fun theSheetsXPWinsOverWhatTheReputationImplies() {
        val session = SessionFactory.session(reputation = 4.0)
        val progress = pathfinder.progress(session, settings(sheetXP = 2.0, session = session))
        assertEquals(2.0, progress.xp)
        assertEquals(XPSource.Chronicle, progress.xpSource)
        assertEquals(Track.Slow, progress.track)
        assertEquals(TrackSource.Chronicle, progress.trackSource)
    }

    @Test
    fun theFullAmountMeansNormalTrack() {
        val session = SessionFactory.session(reputation = 2.0)
        val progress = pathfinder.progress(session, settings(sheetXP = 4.0, session = session))
        assertEquals(4.0, progress.xp)
        assertEquals(Track.Normal, progress.track)
        assertEquals(TrackSource.Chronicle, progress.trackSource)
    }

    @Test
    fun xpTheAdventureCannotGiveIsNotCounted() {
        val session = SessionFactory.session(reputation = 4.0)
        val progress = pathfinder.progress(session, settings(sheetXP = 9.0, session = session))
        assertEquals(4.0, progress.xp)
        assertEquals(XPSource.Rules, progress.xpSource)
        assertEquals(TrackSource.Inferred, progress.trackSource)
    }

    @Test
    fun anUnreadXPChangesNothing() {
        val session = SessionFactory.session(reputation = 4.0)
        val withSheet = pathfinder.progress(session, settings(sheetXP = null, session = session))
        assertEquals(pathfinder.progress(session, CharacterSettings()), withSheet)
    }

    @Test
    fun theUsersOwnCorrectionBeatsTheSheet() {
        val session = SessionFactory.session(reputation = 4.0)
        val corrected = settings(sheetXP = 2.0, session = session)
            .withOverride(SessionOverride(track = Track.Normal), session)
        val progress = pathfinder.progress(session, corrected)
        assertEquals(4.0, progress.xp)
        assertEquals(TrackSource.Override, progress.trackSource)
        assertEquals(XPSource.Rules, progress.xpSource)
    }

    /** An adventure whose kind has no rule: the sheet's XP replaces the estimate, and the track stays as it was. */
    @Test
    fun theSheetReplacesAnEstimate() {
        val session = SessionFactory.session(title = "Free RPG Day Adventure", summary = "", reputation = null)
        val progress = pathfinder.progress(session, settings(sheetXP = 12.0, session = session))
        assertEquals(12.0, progress.xp)
        assertEquals(XPSource.Chronicle, progress.xpSource)
        assertNotEquals(TrackSource.Chronicle, progress.trackSource)
    }

    @Test
    fun aLedgerSavedWithoutSheetReadingsReadsAsHavingNone() {
        val older = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), """{"earned":{}}""")
        assertEquals(emptyMap(), older.sheetReadings)
    }
}
