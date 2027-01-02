package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.store.attach
import io.github.scooper4711.chroniclekeeper.record.store.attachChronicle
import io.github.scooper4711.chroniclekeeper.record.store.deleteUnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.recordimport.ImportFixture
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** Taking imports back with the real store and files. */
class TakeBackLatestTest {
    @TempDir
    lateinit var base: File

    private val valeria = ImportFixture.VALERIA

    @Test
    fun takenBackRightAwayTheRecordIsAsItWas() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        val ledger = desk.texts.first()
        desk.write(ImportDesk.sessions, ImportDesk.purchases)
        // The copies hold the whole record, and go when the import is finished.
        assertEquals(listOf("Imports/000001", "Imports/000001/finished.json"), desk.notes)
        val later = desk.restarted()
        val taken = later.importer.takeBackLatest()
        assertTrue(taken.purchases.isEmpty() && taken.sessions.isEmpty())
        later.checkOwnRecord()
        assertEquals(ledger to emptyList(), later.texts.first() to later.notes)
    }

    /** A power cut can bring the note of an undone import back. It is offered once more then, and changes nothing. */
    @Test
    fun undoneTwiceIsHarmless() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.write(ImportDesk.sessions, ImportDesk.purchases)
        val note = File(desk.folder, "Imports/000001/finished.json")
        val text = note.readText()
        desk.importer.takeBackLatest()
        note.parentFile.mkdirs()
        note.writeText(text)
        val again = desk.restarted()
        assertNull(again.importer.interrupted())
        val taken = again.importer.takeBackLatest()
        assertEquals(TakenBack(taken.note, emptyList(), emptyList()), taken)
        again.checkOwnRecord()
        assertEquals(emptyList(), again.notes)
    }

    @Test
    fun whatWasEditedSinceStaysAndIsNamed() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.write(ImportDesk.sessions, ImportDesk.purchases)
        val two = desk.wealth.purchases.getValue(ImportDesk.sword).withQuantity(2)
        desk.editWealth { it.copy(purchases = it.purchases + (two.id to two), earned = it.earned + ("1234#1" to 999L)) }
        val taken = desk.importer.takeBackLatest()
        assertEquals(listOf(TakenBack.Kept(valeria, "Longsword")), taken.purchases)
        assertEquals(listOf(TakenBack.Kept(valeria, "#6-02: The Lantern Fair")), taken.sessions)
        val own = ImportDesk.ownSettings.getValue(valeria).wealth
        assertEquals(own.copy(earned = own.earned + ("1234#1" to 999L)).add(two), desk.wealth)
    }

    /** The rope was bought after the imported session, which stays for it, with its gold. */
    @Test
    fun whatThePlayerAddedSinceIsNeverRemoved() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.write(ImportDesk.sessions, ImportDesk.purchases)
        val rope = ImportFixture.purchase("later", "Rope", 50).movedTo(ImportDesk.newSession, soldAfter = null)
        desk.editWealth { it.add(rope) }
        desk.edit { it.copy(notes = "Typed later") }
        val taken = desk.importer.takeBackLatest()
        assertEquals("Typed later", desk.store.settings(valeria).notes)
        assertEquals(setOf("mine", "later"), desk.wealth.purchases.keys)
        assertEquals(listOf(TakenBack.Kept(valeria, "#7-01")), taken.sessions)
        assertEquals(mapOf("1234#2" to 500L, ImportDesk.newSession to 2000L), desk.wealth.earned)
    }

    @Test
    fun aSessionWithAChronicleSheetStays() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.useLibrary()
        desk.write(ImportDesk.sessions)
        desk.store.attachChronicle("%PDF-1.4 made up".toByteArray(), desk.importedSession(), valeria)
        assertEquals(listOf("#7-01"), desk.importer.takeBackLatest().sessions.map { it.name })
        assertTrue(ImportDesk.newSession in desk.wealth.sheetReadings)
    }

    @Test
    fun anImportedSessionCanBeDeleted() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.useLibrary()
        desk.write(ImportDesk.sessions)
        desk.store.deleteUnreportedSheet(desk.importedSession(), valeria)
        assertNull(desk.store.errorMessage.value)
        assertEquals(mapOf("1234#1" to 1370L, "1234#2" to 500L), desk.wealth.earned)
        assertEquals(emptyList(), desk.importer.takeBackLatest().sessions)
        desk.checkOwnRecord()
    }

    /** Once paizo.com lists it, it is no longer the import's. What was bought after it goes. */
    @Test
    fun aReportedSessionStaysAndIsNamed() = storeTest { scope ->
        val first = ImportDesk(scope, base)
        first.write(ImportDesk.sessions, ImportDesk.purchases)
        val desk = first.restarted(reporting = ImportDesk.report)
        assertEquals("1234#9", desk.wealth.purchases[ImportDesk.potion]?.boughtAfter)
        // The same files again bring nothing.
        assertTrue(desk.plan(ImportDesk.sessions, ImportDesk.purchases).preview.changes.isEmpty())
        val reading = desk.wealth.sheetReadings["1234#9"]
        val taken = desk.importer.takeBackLatest()
        assertEquals(listOf(TakenBack.Kept(valeria, "#7-01: Made Up")), taken.sessions)
        assertEquals(emptyList(), taken.purchases)
        assertEquals(mapOf("1234#2" to 500L, "1234#9" to 2000L), desk.wealth.earned)
        assertEquals(mapOf("1234#9" to reading), desk.wealth.sheetReadings)
        assertEquals(setOf("mine"), desk.wealth.purchases.keys)
    }

    /** The report named another of the player's characters, and the player moved the session there. */
    @Test
    fun attachedToAnotherCharacterItStaysThere() = storeTest { scope ->
        val first = ImportDesk(scope, base)
        first.write(ImportDesk.sessions, ImportDesk.purchases)
        val pips = ImportFixture.session("#7-01: Made Up", 9, "2026-12-30", ImportFixture.summaries[1])
        val desk = first.restarted(reporting = pips)
        desk.store.attach(PendingSheetMatcher.Match(desk.importedSession(), valeria, pips, ImportFixture.PIP))
        val taken = desk.importer.takeBackLatest()
        assertEquals(listOf(TakenBack.Kept(ImportFixture.PIP, "#7-01: Made Up")), taken.sessions)
        assertEquals(mapOf("1234#9" to 2000L), desk.store.settings(ImportFixture.PIP).wealth.earned)
        assertEquals(ImportDesk.ownSettings.getValue(valeria).wealth, desk.wealth)
    }

    @Test
    fun twoImportsAreTakenBackInOrder() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.write(ImportDesk.purchases, ImportDesk.sessions)
        val between = desk.saved
        // It fills in a sale of what the first one brought.
        desk.write(
            ImportFixture.file(
                "Character,Item,Bought After,Sold After\n2001,Longsword,#6-02,#6-05\n2001,Candle (10),#6-05,"
            )
        )
        assertEquals("1234#2", desk.wealth.purchases[ImportDesk.sword]?.soldAfter)
        desk.importer.takeBackLatest()
        assertEquals(between, desk.saved)
        desk.importer.takeBackLatest()
        desk.checkOwnRecord()
    }

    /** Another player signs in on this phone. Neither is offered the other's import, nor pushes one out. */
    @Test
    fun eachPlayerHasTheirOwnFive() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        val note = desk.write(ImportDesk.sessions, ImportDesk.purchases)
        val imported = desk.saved
        desk.store.signOut()
        assertEquals(emptyList(), desk.importer.imports())
        val other = CharacterSummary("654321-2001", Campaign.Pathfinder2, "Somebody Else", emptyList(), emptyList())
        desk.saveAccount(AccountSnapshot(listOf(other), emptyList(), fetchedAt = ImportFixture.now))
        desk.store.load()
        assertFailsWith<ImportFailure.NothingToTakeBack> { desk.importer.takeBackLatest() }
        assertEquals(imported, desk.saved)
        for (price in 1..6) desk.write(ImportDesk.trinket(price))
        assertEquals(5, desk.importer.imports().size)
        desk.saveAccount(ImportDesk.account())
        desk.store.load()
        assertEquals(listOf(note), desk.importer.imports())
        desk.importer.takeBackLatest()
        assertEquals(ImportDesk.ownSettings.getValue(valeria), desk.saved[valeria])
        assertEquals(CharacterSettings(), desk.saved[ImportFixture.PIP])
    }

    /** A newer version's note is kept, and nothing is offered or done by it. So is one that can't be read. */
    @Test
    fun aNoteThisVersionCannotReadIsLeftAlone() = storeTest { scope ->
        for (state in listOf("finished", "importing", "another-state")) {
            for (change in listOf<(String) -> String>({ it.replace("\"format\": 1", "\"format\": 2") }, { "{" })) {
                val desk = ImportDesk(scope, base)
                desk.write(ImportDesk.sessions)
                val finished = File(desk.folder, "Imports/000001/finished.json")
                val text = change(finished.readText())
                finished.delete()
                val newer = File(finished.parentFile, "$state.json").apply { writeText(text) }
                assertEquals(emptyList<ImportNote>() to null, desk.importer.imports() to desk.importer.interrupted())
                assertFailsWith<ImportFailure.NothingToTakeBack> { desk.importer.takeBackLatest() }
                for (price in 1..6) desk.write(ImportDesk.trinket(price))
                assertEquals(5 to text, desk.importer.imports().size to newer.readText())
            }
        }
    }
}
