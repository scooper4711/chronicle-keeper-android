package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.useChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.recordimport.ImportFile
import io.github.scooper4711.chroniclekeeper.recordimport.ImportFixture
import io.github.scooper4711.chroniclekeeper.recordimport.ItemFinder
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope

/**
 * Every step an import takes on the disk, its own and the save's. A test can look at the disk before one, which is what
 * an app that stops there leaves behind, or make one fail.
 */
class Steps {
    val taken = mutableListOf<String>()
    var before: (Int) -> Unit = {}
    var failing: (String) -> Boolean = { false }

    fun take(name: String, work: () -> Unit) {
        before(taken.size)
        taken += name
        if (failing(name)) throw IOException("Made up: no space left")
        work()
    }
}

private class SteppingDisk(private val steps: Steps) : ImportDisk {
    override fun write(file: File, bytes: ByteArray) =
        steps.take("write ${file.name}") { DeviceDisk.write(file, bytes) }

    override fun move(from: File, to: File) =
        steps.take("move ${from.name} to ${to.name}") { DeviceDisk.move(from, to) }

    override fun delete(file: File) = steps.take("delete ${file.name}") { DeviceDisk.delete(file) }

    override fun sync(folder: File) = steps.take("sync ${folder.name}") { DeviceDisk.sync(folder) }
}

/** Writes the record's two files as the app does, each as a step. */
private class SteppingRepository(
    private val files: FileCharacterRepository,
    private val steps: Steps
) : CharacterRepository by files {
    override fun saveSettings(settings: Map<String, CharacterSettings>) {
        val old = recordFiles.map { if (it.exists()) it.readBytes() else null }
        files.saveSettings(settings)
        val new = recordFiles.map { it.readBytes() }
        for ((file, bytes) in recordFiles.zip(old)) if (bytes == null) file.delete() else file.writeBytes(bytes)
        for ((file, bytes) in recordFiles.zip(new)) save(file, bytes)
    }

    private fun save(file: File, bytes: ByteArray) = try {
        steps.take("save ${file.name}") { file.writeBytes(bytes) }
    } catch (_: IOException) {
        throw RepositoryError("Saving", "made up")
    }
}

/** The app's folder on a device with the real store and files in it, and what the tests do there. */
class ImportDesk(private val scope: CoroutineScope, private val base: File, copied: File? = null) {
    val steps = Steps()
    val folder: File = copied ?: newFolder()
    private val files = FileCharacterRepository(folder)
    val store: CharacterStore
    val importer: RecordImporter

    init {
        if (copied == null) {
            files.saveSnapshot(account())
            files.saveSettings(ownSettings)
        }
        store = CharacterStore(SteppingRepository(files, steps), scope, { account() })
        store.load()
        importer = RecordImporter(store, File(folder, "Imports"), SteppingDisk(steps))
    }

    val wealth: CharacterWealth get() = store.settings(ImportFixture.VALERIA).wealth

    /** What the files hold. */
    val saved: Map<String, CharacterSettings> get() = files.loadSettings()

    /** The record's files as text. */
    val texts: List<String?> get() = files.recordFiles.map { if (it.exists()) it.readText() else null }

    val notes: List<String>
        get() = File(folder, "Imports").walkTopDown().drop(1).map { it.relativeTo(folder).path }.toList().sorted()

    fun plan(vararg files: ImportFile): ImportPlan = importer.plan(files.toList(), items, ImportFixture.now)

    fun write(vararg files: ImportFile): ImportNote = importer.write(plan(*files), items)

    fun edit(change: (CharacterSettings) -> CharacterSettings) = store.update(ImportFixture.VALERIA, change)

    fun editWealth(change: (CharacterWealth) -> CharacterWealth) = edit { it.copy(wealth = change(it.wealth)) }

    /** The app closed and opened again. */
    fun restarted(): ImportDesk = ImportDesk(scope, base, copy())

    /** The app opened again when paizo.com lists these sessions too. */
    fun restarted(reporting: PlayedSession): ImportDesk {
        files.saveSnapshot(account(listOf(reporting)))
        return restarted().apply { useLibrary() }
    }

    /** The app opened again after it was stopped before each step of `work`, and after the last one. */
    fun stoppedAtEachStep(work: () -> Unit): List<ImportDesk> {
        val copies = mutableListOf<File>()
        steps.before = { copies += copy() }
        work()
        steps.before = {}
        return (copies + copy()).map { ImportDesk(scope, base, it) }
    }

    /** The app opened again after it was stopped right before this step of `work`. */
    fun stoppedBefore(step: String, work: () -> Unit): ImportDesk {
        val start = steps.taken.size
        val desks = stoppedAtEachStep(work)
        return desks[steps.taken.drop(start).indexOf(step).also { check(it >= 0) { "${steps.taken}" } }]
    }

    fun useLibrary() = store.useChronicleLibrary(ChronicleLibrary(File(folder, "Chronicles")))

    fun sessions(): List<SessionProgress> =
        store.roster.value.characters.first { it.id == ImportFixture.VALERIA }.sessions

    /** The imported session while paizo.com doesn't list it. */
    fun importedSession(): PlayedSession = sessions().first { !it.isReported }.session

    /** Nothing of an import is left, in what the app shows and in the files. An empty character counts as none. */
    fun checkOwnRecord(hint: String = "") {
        assertEquals(ownSettings, saved.filterValues { it != CharacterSettings() }, hint)
        assertEquals(saved, store.allSettings.value, hint)
    }

    fun saveAccount(snapshot: AccountSnapshot) = files.saveSnapshot(snapshot)

    private fun copy(): File = newFolder().also { folder.copyRecursively(it, overwrite = true) }

    private fun newFolder(): File = Files.createTempDirectory(base.toPath(), "app").toFile()

    companion object {
        val items = ItemFinder(ItemPriceList(ImportFixture.items))

        /** Gold, a corrected XP (in settings.json) and a session paizo.com doesn't list yet. */
        val sessions = ImportFixture.file(
            "Character,Date,Scenario,Gold,XP\n2001,2026-10-03,#6-02,13.7,1\n2001,2026-12-31,#7-01,20,",
            "sessions.csv"
        )
        val purchases = ImportFixture.file(
            "Character,Item,Bought After\n2001,Longsword,#6-02\n2001,Healing Potion (Minor),#7-01\n" +
                "2002,Wanderer's Staff,",
            "purchases.csv"
        )
        val newSession = "unreported/import-${sessions.id}-0000003"
        val sword = "import-${purchases.id}-0000002"
        val potion = "import-${purchases.id}-0000003"

        /** What paizo.com lists later for the new session. */
        val report = ImportFixture.session("#7-01: Made Up", number = 9, day = "2026-12-30")

        /** What the player typed before any import. */
        val ownSettings: Map<String, CharacterSettings> = ImportFixture.settings.mapValues { (_, settings) ->
            val locket = ImportFixture.purchase("mine", "Grandmother's Locket", 300)
            val wealth = settings.wealth.copy(earned = mapOf("1234#2" to 500L)).add(locket)
            settings.copy(notes = "Mine", wealth = wealth)
        }

        fun account(reporting: List<PlayedSession> = emptyList()) = AccountSnapshot(
            ImportFixture.summaries, ImportFixture.sessions + reporting, fetchedAt = ImportFixture.now
        )

        fun trinket(price: Int) = ImportFixture.file("Character,Item,Price\n2001,Trinket $price,$price")
    }
}
