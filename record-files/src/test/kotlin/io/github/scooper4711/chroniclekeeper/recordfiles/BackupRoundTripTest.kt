package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.recordfiles.SessionsFile.NumberOrigin
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What is written and read again is what it was, for every field, also after a trip through a spreadsheet. */
class BackupRoundTripTest {
    private val valeria = RecordFixture.VALERIA
    private val sessionRows = SessionsFile.rows(CSVTable.of(BackupTrip.files().getValue(SessionsFile.NAME)))

    private fun changed(change: (CharacterSettings) -> CharacterSettings): Map<String, CharacterSettings> =
        RecordFixture.settings + (valeria to change(RecordFixture.settings.getValue(valeria)))

    private fun CharacterSettings.withWealth(change: (CharacterWealth) -> CharacterWealth) =
        copy(wealth = change(wealth))

    @Test
    fun everyFieldComesBack() = assertEquals(RecordFixture.settings, BackupTrip.restored(BackupTrip.files()))

    @Test
    fun aBackupRestoredRightAwayChangesNothing() {
        assertEquals(RecordFixture.settings, BackupTrip.restored(BackupTrip.files(), RecordFixture.settings))
    }

    /** A spreadsheet in a country with decimal commas writes semicolons, and takes the apostrophes for its own. */
    @Test
    fun aTripThroughASpreadsheetLosesNothing() {
        val traveled = BackupTrip.throughASpreadsheet(BackupTrip.files())
        assertEquals(RecordFixture.settings, BackupTrip.restored(traveled))
    }

    @Test
    fun aValueChangedSinceGoesBackEvenToEmpty() {
        val since = changed { settings ->
            settings.withOverride(SessionOverride(xp = 2.0), RecordFixture.sessions[0]).withWealth {
                it.add(it.purchases.getValue("p2").soldAt("1234#3"))
                    .copy(earned = it.earned + ("1234#3" to 999), chronicleNumbers = mapOf("1234#1" to 4))
            }
        }
        assertEquals(RecordFixture.settings, BackupTrip.restored(BackupTrip.files(), since))
    }

    /** What was told about a session is the player's, also once paizo.com no longer lists it. */
    @Test
    fun aCorrectionToASessionNoLongerListedComesBack() {
        val override = SessionOverride(xp = 2.0)
        val settings = changed { it.copy(overrides = it.overrides + ("99#8" to override)) }
        val files = BackupTrip.files(RecordFixture.roster(settings))
        assertEquals(settings, BackupTrip.restored(files))
        val emptied = SessionsFile.rows(table("Session ID,XP\n99#8,\n")).first()
            .restored(settings.getValue(valeria), "99#8", null, Currency.Gold)
        assertEquals(RecordFixture.settings[valeria], emptied)
    }

    @Test
    fun aCountedNumberIsWrittenAndNeverTakenForATypedOne() {
        val rows = sessionRows.filter { it.character.value == valeria }.associateBy { it.sessionID.value }
        // The sheet that paizo.com doesn't list yet is a session too. The one it no longer lists has no number.
        assertEquals(setOf<String?>("1234#1", "1234#2", "1234#3", "unreported/abc", "99#7"), rows.keys)
        assertEquals(Cell.Empty, rows.getValue("99#7").chronicle)
        assertEquals(Cell.Value(NumberOrigin.Typed), rows.getValue("1234#2").chronicleFrom)
        assertEquals(Cell.Value(7), rows.getValue("1234#2").knownChronicle)
        for (id in listOf("1234#1", "1234#3", "unreported/abc")) {
            val row = rows.getValue(id)
            assertIs<Cell.Value<Int>>(row.chronicle)
            assertEquals(Cell.Value(NumberOrigin.Counted), row.chronicleFrom)
            assertEquals(Cell.Empty, row.knownChronicle)
        }
    }

    /** What a person reads of a session, for the preview. */
    @Test
    fun aSessionIsDescribedForPeople() {
        val row = sessionRows.first { it.sessionID.value == "1234#1" }
        assertEquals(Cell.Value(LocalDate.of(2026, 10, 3)), row.date)
        assertEquals(Cell.Value("6-02"), row.scenario)
        assertEquals(Cell.Value("#6-02: The Lantern Fair"), row.title)
        assertEquals(Cell.Value("A. Gamemaster"), row.gameMaster)
    }

    @Test
    fun placesAreWrittenForPeopleToo() {
        val data = BackupTrip.files().getValue(PurchasesFile.NAME)
        val rows = PurchasesFile.rows(CSVTable.of(data)).associateBy { it.purchaseID.value }
        assertEquals(Cell.Value(LedgerPlace.Adventure("6-02")), rows.getValue("p2").boughtAfter)
        // The second time it was played, its number would mean the first: the day says which.
        assertEquals(Cell.Value(LedgerPlace.Start), rows.getValue("p1").boughtAfter)
        assertEquals(Cell.Value(LedgerPlace.Day(LocalDate.of(2026, 12, 5))), rows.getValue("p1").soldAfter)
        assertEquals(Cell.Value(LedgerPlace.Start), rows.getValue("p3").soldAfter)
    }

    /** Only its ID is known: the date or the number of an adventure nobody lists would be a guess. */
    @Test
    fun aPlaceNoLongerListedKeepsItsID() {
        val settings = changed { own -> own.withWealth { it.add(it.purchases.getValue("p2").movedTo("99#7", null)) } }
        val files = BackupTrip.files(RecordFixture.roster(settings))
        val row = PurchasesFile.rows(CSVTable.of(files.getValue(PurchasesFile.NAME)))
            .first { it.purchaseID.value == "p2" }
        assertEquals(Cell.Empty, row.boughtAfter)
        assertEquals(Cell.Value("99#7"), row.boughtAfterID)
        assertEquals(settings, BackupTrip.restored(files))
    }
}
