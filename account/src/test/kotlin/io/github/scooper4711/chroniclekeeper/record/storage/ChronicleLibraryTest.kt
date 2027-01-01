package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

private val chronicleBytes = "%PDF-1.4 a chronicle".toByteArray()

/** The chronicle sheet library, on a plain folder; the iCloud tests of its Swift suite are left out (A1.6). */
class ChronicleLibraryTest {
    @TempDir
    lateinit var base: File

    private val library get() = ChronicleLibrary(File(base, "chronicles"))

    /** Where the fixture session's sheet goes now. */
    private fun sheet(library: ChronicleLibrary): File = library.file("123456-2001", SessionFactory.session())

    private fun ChronicleLibrary.pending(name: String): File = assertNotNull(pendingSheet(name))

    /** Saves a sheet where 1.0.0 put it, under the character's name at the time. */
    private fun saveNamedSheet(library: ChronicleLibrary, name: String = "Sample Hero"): File {
        val file = File(library.folder, "$name/1234#1#$name.pdf")
        library.save(chronicleBytes, file)
        return file
    }

    private fun unreported(id: String): PlayedSession = SessionFactory.session().copy(unreportedID = id)

    @Test
    fun filesGoInAFolderPerCharacterNumberNamedAfterTheSession() {
        val library = ChronicleLibrary(File("/Chronicles"))
        val session = SessionFactory.session(sessionNumber = 2, eventCode = "1234567", characterName = "Sample Hero")
        assertEquals(File("/Chronicles/123456-2001/1234567#2.pdf"), library.file("123456-2001", session))
    }

    @Test
    fun findsSheetsFiledByNameWhateverTheCharacterIsCalledNow() {
        val library = library
        val named = saveNamedSheet(library)
        library.save(chronicleBytes, sheet(library))
        assertEquals(mapOf("1234#1" to named), library.namedFiles())
    }

    @Test
    fun prefersTheOriginalToAnICloudConflictCopy() {
        val library = library
        val original = saveNamedSheet(library)
        library.save(chronicleBytes, File(original.parentFile, "1234#1#Sample Hero 2.pdf"))
        assertEquals(mapOf("1234#1" to original), library.namedFiles())
    }

    /** A sheet whose session paizo.com doesn't list yet waits in the pending folder (R1.14). */
    @Test
    fun anUnreportedSheetGoesInThePendingFolder() {
        val library = ChronicleLibrary(File("/Chronicles"))
        val file = library.file("123456-2001", unreported("a-b"))
        assertEquals(File("/Chronicles/Pending/123456-2001/a-b.pdf"), file)
        assertEquals(file, library.pendingSheet(ChronicleLibrary.pendingFile("123456-2001", "a-b")))
    }

    @Test
    fun pendingSheetsAreNotTakenForSheetsFiledByName() {
        val library = library
        library.save(chronicleBytes, library.pending("123456-2001/a"))
        library.save(chronicleBytes, library.pending("123456-2001/1234#1#Sample Friend"))
        assertTrue(library.namedFiles().isEmpty())
    }

    @Test
    fun adoptingAPendingSheetMovesItToItsSessionAndTidiesItsFolder() {
        val library = library
        val pending = library.pending("123456-2001/a")
        library.save(chronicleBytes, pending)
        val file = sheet(library)
        assertEquals(file, library.adopt(pending, file))
        assertContentEquals(chronicleBytes, file.readBytes())
        assertFalse(pending.parentFile.exists())
    }

    @Test
    fun aMissingLibraryHasNoNamedSheets() {
        assertTrue(library.namedFiles().isEmpty())
    }

    @Test
    fun movesASheetFiledByNameAndTidiesItsFolder() {
        val library = library
        val named = saveNamedSheet(library)
        val file = sheet(library)
        assertEquals(file, library.moveNamedFile(named, file))
        assertContentEquals(chronicleBytes, file.readBytes())
        assertFalse(named.parentFile.exists())
    }

    @Test
    fun leavesASheetFiledByNameThatCantBeMoved() {
        val library = library
        val named = saveNamedSheet(library)
        // A file where the new folder would go stops the move.
        val blocked = File(library.folder, "blocked")
        library.save(chronicleBytes, blocked)
        assertEquals(named, library.moveNamedFile(named, File(blocked, "1234#1.pdf")))
        assertTrue(library.hasFile(named))
    }

    @Test
    fun savesAndFindsAFile() {
        val library = library
        val file = sheet(library)
        assertFalse(library.hasFile(file))
        library.save(chronicleBytes, file)
        assertTrue(library.hasFile(file))
        assertContentEquals(chronicleBytes, file.readBytes())
    }

    @Test
    fun removingAMissingFileDoesNothing() {
        val library = library
        library.remove(sheet(library))
    }

    @Test
    fun savedFileCanBeRemoved() {
        val library = library
        val file = sheet(library)
        library.save(chronicleBytes, file)
        library.remove(file)
        assertFalse(library.hasFile(file))
    }

    @Test
    fun standardFallsBackToALocalFolderWithoutICloud() {
        assertEquals(File(base, "Chronicles"), ChronicleLibrary.under(base).folder)
    }

    @Test
    fun namesAreSafeForFiles() {
        for ((name, expected) in listOf("A/B: C" to "A-B- C", " ..Hidden. " to "Hidden", "" to "File")) {
            assertEquals(expected, DocumentFileName.of(name), name)
        }
    }

    // Tests of the port's own.

    @Test
    fun aSheetIsNeverMovedOverAnotherOne() {
        val library = library
        val named = saveNamedSheet(library)
        val file = sheet(library)
        library.save("another sheet".toByteArray(), file)
        assertEquals(named, library.moveNamedFile(named, file))
        assertContentEquals("another sheet".toByteArray(), file.readBytes())
        assertContentEquals(chronicleBytes, named.readBytes())
    }

    @Test
    fun aFolderThatStillHoldsFilesIsNotTidiedAway() {
        val library = library
        val pending = library.pending("123456-2001/a")
        library.save(chronicleBytes, pending)
        library.save(chronicleBytes, library.pending("123456-2001/b"))
        library.adopt(pending, sheet(library))
        assertTrue(library.pending("123456-2001/b").exists())
    }

    @Test
    fun aFileThatIsNotThereIsNotMoved() {
        val library = library
        val missing = library.pending("123456-2001/missing")
        assertEquals(missing, library.adopt(missing, sheet(library)))
        assertFalse(sheet(library).exists())
    }

    @Test
    fun theOriginalIsTheShortestNameAndTheFirstOfEqualLengths() {
        val library = library
        val first = File(library.folder, "A/1234#1#A.pdf")
        val second = File(library.folder, "B/1234#1#B.pdf")
        library.save(chronicleBytes, second)
        library.save(chronicleBytes, first)
        library.save(chronicleBytes, File(library.folder, "C/1234#1#CCC.pdf"))
        assertEquals(mapOf("1234#1" to first), library.namedFiles())
    }

    @Test
    fun onlyNamesOfThreePartsAreFiledByName() {
        val library = library
        library.save(chronicleBytes, File(library.folder, "A/1234#1.pdf"))
        library.save(chronicleBytes, File(library.folder, "A/1234#1#A.txt"))
        library.save(chronicleBytes, File(library.folder, "A/1234#1#A#extra.pdf"))
        assertEquals(setOf("1234#1"), library.namedFiles().keys)
        assertEquals("A/1234#1#A#extra.pdf", library.namedFiles().getValue("1234#1").toRelativeString(library.folder))
    }

    @Test
    fun filedSheetsAreListedByNameForEachFolderThatHasOne() {
        val library = library
        val one = File(library.folder, "123456-2001/1234#1.pdf")
        val two = File(library.folder, "123456-2002/1234#1.pdf")
        library.save(chronicleBytes, one)
        library.save(chronicleBytes, two)
        saveNamedSheet(library)
        library.save(chronicleBytes, library.pending("123456-2001/1234#9"))
        library.save(chronicleBytes, File(library.folder, "123456-2001/notes.txt"))
        library.save(chronicleBytes, File(library.folder, "loose.pdf"))
        assertEquals(mapOf("1234#1" to listOf(one, two)), library.filedSheets())
        assertTrue(ChronicleLibrary(File(base, "none")).filedSheets().isEmpty())
    }

    @Test
    fun aSaveThatCantBeMadeNamesTheChronicleAndNeverAPath() {
        val library = library
        val blocked = File(library.folder, "blocked")
        library.save(chronicleBytes, blocked)
        val error = assertFailsWith<RepositoryError> { library.save(chronicleBytes, File(blocked, "1234#1.pdf")) }
        assertEquals("Saving the chronicle 1234#1", error.operation)
        assertFalse(error.message.orEmpty().contains(base.path))
    }

    @Test
    fun aFileThatCantBeRemovedIsReported() {
        val library = library
        val folderWithFile = File(library.folder, "123456-2001/1234#1.pdf")
        library.save(chronicleBytes, File(folderWithFile, "inside"))
        val error = assertFailsWith<RepositoryError> { library.remove(folderWithFile) }
        assertEquals("Removing the chronicle 1234#1", error.operation)
        assertEquals("the file can't be removed (DirectoryNotEmptyException)", error.failure)
    }

    @Test
    fun aSaveLeavesNoTemporaryFileBehind() {
        val library = library
        val file = sheet(library)
        library.save(chronicleBytes, file)
        library.save("a newer copy".toByteArray(), file)
        assertEquals(listOf(file.name), file.parentFile.list().orEmpty().toList())
    }

    @Test
    fun aPendingNameThatIsNotAFolderAndAFileHasNoPlace() {
        val library = ChronicleLibrary(File("/Chronicles"))
        val wrong = listOf(
            "", "a", "123456-2001/", "/a", "123456-2001/a/b", "../a", "123456-2001/..", "./a",
            "123456-2001/a\u0000", " 123456-2001/a", "123456-2001/a."
        )
        for (name in wrong) assertNull(library.pendingSheet(name), name)
        assertEquals(File("/Chronicles/Pending/123456-2001/a.pdf"), library.pendingSheet("123456-2001/a"))
    }
}
