package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.io.File
import kotlin.test.assertNotNull
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/**
 * What the store tests of unreported sheets share, as the Swift's `UnreportedStoreTesting` does: a store on an
 * account a test can change, with a library. Sample Hero and Sample Friend stand for the Swift factory's two
 * characters.
 */
abstract class UnreportedStoreTesting {
    @TempDir
    lateinit var base: File

    private var libraries = 0

    val hero: String = UnreportedFactory.HERO
    val friend: String = UnreportedFactory.FRIEND
    val pdf: ByteArray = "%PDF-1.4 a chronicle".toByteArray()
    val key: String = "unreported/a"

    /** The session the GM reports for the sheet. */
    val reported: PlayedSession =
        SessionFactory.session(title = "#6-05: Sample Scenario 5", sessionNumber = 2, eventCode = "777")

    /** A library in a folder of its own. */
    fun library(): ChronicleLibrary {
        libraries += 1
        return ChronicleLibrary(File(base, "chronicles-$libraries"))
    }

    suspend fun CoroutineScope.store(
        account: AccountBox,
        library: ChronicleLibrary = library(),
        repository: CharacterRepository = InMemoryCharacterRepository()
    ): CharacterStore {
        val store = store(repository) { account.value }
        store.refresh()
        store.useChronicleLibrary(library)
        return store
    }

    /** Adds a sheet as the confirmation does: the PDF, then what was read. */
    fun add(reading: SheetReading, store: CharacterStore, id: String = "a") {
        val sheet = newSheet(id)
        store.attachChronicle(pdf, sheet, hero)
        store.keep(reading, sheet, hero)
    }

    /** The hero's unreported sheet, as the roster shows it. */
    fun sheet(store: CharacterStore): PlayedSession =
        assertNotNull(record(hero, store).sessions.firstOrNull { !it.isReported }).session

    /** The session a sheet being added stands for, before anything is kept for it. */
    fun newSheet(id: String = "a", number: String = hero): PlayedSession =
        UnreportedSheet.session(id, SheetReading(), UnreportedFactory.summary(number))
}

/** The account with these sessions added, as after a GM's report. */
fun AccountBox.report(sessions: List<PlayedSession>) {
    replace(value.sessions + sessions)
}

