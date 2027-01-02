package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.adventures.AdventureKind
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureLevels
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.progress.XPSource
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory.reading
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A chronicle sheet added before paizo.com lists its session counts as a session (R1.14). The Swift suite's tests of
 * who can play, the rewards and the ledger wait for their packages (`port-notes.tsv`).
 */
class UnreportedSessionTest {
    private val title = "#6-05: Sample Ashes"

    private fun hero(sheets: Map<String, SheetReading>, sessions: List<PlayedSession>? = null): CharacterRecord {
        val roster = sessions?.let { UnreportedFactory.roster(sheets, it) } ?: UnreportedFactory.roster(sheets)
        return roster.characters[0]
    }

    @Test
    fun aSheetIsASessionOfItsCharacterMarkedAsUnreported() {
        val record = hero(mapOf("a" to reading()))
        val unreported = assertNotNull(record.sessions.firstOrNull())
        assertEquals(2, record.sessions.size)
        assertEquals(1, record.unreportedCount)
        assertFalse(unreported.isReported)
        assertEquals("unreported/a", unreported.id)
        assertEquals("unreported/a", unreported.session.keyWithinCharacter)
        assertEquals("#6-05", unreported.session.adventure.title)
        assertEquals(UnreportedFactory.HERO, unreported.session.characterNumber)
        assertEquals(AdventureKind.Scenario, unreported.kind)
        assertTrue(record.sessions[1].isReported)
        assertEquals("1234#1", record.sessions[1].session.keyWithinCharacter)
    }

    @Test
    fun itsXPCountsTowardTheLevelRightAway() {
        val record = hero(mapOf("a" to reading(), "b" to reading(code = "6-08")))
        assertEquals(12.0, record.level.xp)
        assertEquals(2, record.level.level)
        assertEquals(XPSource.Chronicle, record.sessions[0].xpSource)
    }

    @Test
    fun aSheetWithoutXPGetsItsKindsNormalXPOnTheDefaultTrack() {
        val unreported = assertNotNull(hero(mapOf("a" to reading { it.copy(xp = null) })).sessions.firstOrNull())
        assertEquals(4.0, unreported.xp)
        assertEquals(XPSource.Rules, unreported.xpSource)
        assertEquals(TrackSource.CharacterDefault, unreported.trackSource)
    }

    @Test
    fun halfTheXPMeansSlowTrack() {
        val unreported = assertNotNull(hero(mapOf("a" to reading { it.copy(xp = 2.0) })).sessions.firstOrNull())
        assertEquals(Track.Slow, unreported.track)
        assertEquals(TrackSource.Chronicle, unreported.trackSource)
    }

    @Test
    fun itIsDatedOnTheDayPlayedOrElseTheDayItWasAdded() {
        val played = assertNotNull(hero(mapOf("a" to reading())).sessions.firstOrNull())
        assertEquals(SheetDay.date("2026-06-01"), played.date.day)
        assertFalse(played.date.isInferred)
        val added = assertNotNull(hero(mapOf("a" to reading { it.copy(playedOn = null) })).sessions.firstOrNull())
        assertEquals(Instant.ofEpochSecond(1_780_400_000), added.date.day)
    }

    @Test
    fun anotherCharactersSessionOfTheAdventureGivesItsNameAndLevels() {
        val friends = UnreportedFactory.friendsSession(title, eventCode = "9")
        val record = hero(mapOf("a" to reading()), listOf(SessionFactory.session(), friends))
        val unreported = assertNotNull(record.sessions.firstOrNull())
        assertEquals("$title (1\u20134)", unreported.titleWithLevels)
        assertEquals(friends.adventure.productID, unreported.session.adventure.productID)
    }

    /** The name and levels a catalog gave: a sheet played below its adventure's levels is held like any session. */
    @Test
    fun aSheetOfAnAdventureAboveTheCharactersLevelIsHeld() {
        val named = reading { it.copy(title = title, levels = LevelRange(5, 8)) }
        val record = hero(mapOf("a" to named))
        val unreported = assertNotNull(record.sessions.firstOrNull())
        assertEquals("$title (5\u20138)", unreported.titleWithLevels)
        assertTrue(unreported.isOutOfLevelRange)
        assertEquals(4.0, unreported.xpLost)
        assertEquals(4.0, record.level.xp)
    }

    @Test
    fun aSheetWithoutANumberStillShows() {
        val unreported = assertNotNull(hero(mapOf("a" to reading(code = null))).sessions.firstOrNull())
        assertEquals("Chronicle Sheet", unreported.session.adventure.title)
        assertEquals(AdventureKind.Other, unreported.kind)
    }

    @Test
    fun theSheetAddedLastIsListedFirstAmongSheetsOfOneDay() {
        val earlier = reading(code = "6-08") { it.copy(addedAt = Instant.ofEpochSecond(1_780_300_000)) }
        val record = hero(mapOf("z" to earlier, "a" to reading()))
        assertEquals(listOf("unreported/a", "unreported/z", "1234#1#Sample Hero"), record.sessions.map { it.id })
    }

    @Test
    fun aReadingKeptForAReportedSessionMakesNoSession() {
        val wealth = CharacterWealth(sheetReadings = mapOf("1234#1" to reading(code = "6-04")))
        val settings = CharacterSettings(wealth = wealth)
        val roster = CharacterRoster(
            UnreportedFactory.characters, listOf(SessionFactory.session()), mapOf(UnreportedFactory.HERO to settings)
        )
        assertEquals(1, roster.characters[0].sessions.size)
        assertEquals(0, roster.characters[0].unreportedCount)
    }

    @Test
    fun whatMakesTheSessionIsSavedWithTheReadingAndReadBack() {
        val kept = reading {
            it.copy(title = title, levels = LevelRange(1, 4), pendingFile = "123456-2001/a")
        }
        val saved = SavedFormat.json.encodeToString(SheetReading.serializer(), kept)
        assertEquals(kept, SavedFormat.json.decodeFromString(SheetReading.serializer(), saved))
    }

    @Test
    fun aReadingFromBeforeUnreportedSheetsHasNoneOfIt() {
        val saved = """{"source": "pdfText", "clearedWarnings": [], "xp": 4}"""
        val kept = SavedFormat.json.decodeFromString(SheetReading.serializer(), saved)
        assertEquals(4.0, kept.xp)
        assertTrue(kept.title == null && kept.levels == null && kept.playedOn == null)
        assertTrue(kept.addedAt == null && kept.pendingFile == null)
    }

    @Test
    fun aKeyNamesItsSheet() {
        assertEquals("unreported/a", UnreportedSheet.key("a"))
        assertEquals("a", UnreportedSheet.idOfKey("unreported/a"))
        assertNull(UnreportedSheet.idOfKey("1234#1"))
    }

    /** paizo.com dates a session at midnight on the United States' west coast. */
    @Test
    fun aDayIsTheSameMomentAsPaizosDateForIt() {
        assertEquals(Instant.parse("2024-05-25T07:00:00Z"), SheetDay.date("2024-05-25"))
        assertEquals(Instant.parse("2026-01-15T08:00:00Z"), SheetDay.date("2026-01-15"))
        assertNull(SheetDay.date("soon"))
    }

    @Test
    fun aDayIsWrittenAsTheUserSeesItAndReadBack() {
        val oslo = ZoneId.of("Europe/Oslo")
        val lateEvening = Instant.parse("2026-11-21T22:30:00Z")
        assertEquals("2026-11-21", SheetDay.text(lateEvening, oslo))
        val noon = assertNotNull(SheetDay.localDate("2026-11-21", oslo))
        assertEquals("2026-11-21", SheetDay.text(noon, oslo))
        assertEquals(12, noon.atZone(oslo).hour)
    }

    @Test
    fun aRangesSummaryReadsBackAsTheRange() {
        for (range in listOf(LevelRange(1, 4), LevelRange(5, 5))) {
            val adventure = AdventureReference(productID = "", title = "#1-01", summary = range.summaryText)
            assertEquals(range, AdventureLevels.range(adventure, Campaign.Pathfinder2))
        }
    }

    @Test
    fun theWordsSayWhatIsUnreported() {
        val added = Instant.ofEpochSecond(1_780_400_000)
        val format = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()).withZone(ZoneId.systemDefault())
        val day = format.format(added)
        assertEquals("Not reported yet \u00B7 added $day", UnreportedText.caption(added))
        assertEquals("Not reported yet", UnreportedText.caption(null))
        assertEquals("Adventures (1)", UnreportedText.adventuresTitle(hero(emptyMap())))
        assertEquals(
            "Adventures (2 \u00B7 1 not reported)",
            UnreportedText.adventuresTitle(hero(mapOf("a" to reading())))
        )
        assertTrue(UnreportedText.totalsNote(0).isEmpty())
        assertEquals("Includes 1 session paizo.com doesn't have yet", UnreportedText.totalsNote(1))
        assertEquals("Includes 3 sessions paizo.com doesn't have yet", UnreportedText.totalsNote(3))
        assertTrue(UnreportedText.elsewhere("#6-05", "Sample Friend").contains("for Sample Friend"))
    }

    @Test
    fun removingSaysWhatHappensToThePurchasesAndWhetherItCanBeAttached() {
        val plain = UnreportedText.removalMessage(purchases = 0, canAttach = false)
        assertFalse(plain.contains("purchase"))
        assertFalse(plain.contains("attach"))
        assertTrue(UnreportedText.removalMessage(1, false).contains("The purchase made after it"))
        val full = UnreportedText.removalMessage(purchases = 2, canAttach = true)
        assertTrue(full.contains("The 2 purchases made after it"))
        assertTrue(full.contains("attach the sheet"))
    }
}
