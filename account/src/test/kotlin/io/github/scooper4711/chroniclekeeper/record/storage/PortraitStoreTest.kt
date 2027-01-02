package io.github.scooper4711.chroniclekeeper.record.storage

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

/**
 * The file half of `PortraitStoreTests`. Its two tests that decode and scale a picture are the app module's (see
 * `port-notes.tsv`).
 */
class PortraitStoreTest {
    @TempDir
    lateinit var base: File

    private val store get() = PortraitStore(File(base, "Portraits"))
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

    @Test
    fun removesAPortraitAndIgnoresAMissingOne() {
        val store = store
        val name = store.save(png, "123456-2002")
        store.remove(name)
        assertFalse(File(store.folder, name).exists())
        store.remove(name)
        store.remove("")
        assertNull(store.file(""))
    }

    // Tests of the port's own.

    @Test
    fun aPortraitIsSavedUnderANewNameForTheCharacter() {
        val store = store
        val first = store.save(png, "123456-2001")
        val second = store.save(png, "123456-2001")
        assertTrue(first.startsWith("123456-2001-") && first.endsWith(".png"), first)
        assertTrue(Regex("123456-2001-[0-9A-F]{8}\\.png").matches(first), first)
        assertTrue(first != second)
        assertContentEquals(png, File(store.folder, first).readBytes())
        assertEquals(listOf(first, second).sorted(), store.list())
    }

    @Test
    fun theNewNameTakesItsSuffixFromTheCaller() {
        assertEquals("123456-2001-sample.png", store.save(png, "123456-2001") { "sample" })
    }

    @Test
    fun aNumberThatNamesAFolderIsSavedInsideThePortraitsFolder() {
        val name = store.save(png, "../123456/2001") { "sample" }

        assertEquals("-123456-2001-sample.png", name)
        assertEquals(listOf(name), store.list())
        assertEquals(listOf("Portraits"), base.list()?.toList())
    }

    @Test
    fun aPortraitIsLoadedByItsNameAndOneThatIsMissingIsNot() {
        val store = store
        val name = store.save(png, "123456-2001")
        assertContentEquals(png, store.load(name))
        assertNull(store.load("missing.png"))
        assertNull(store.load(""))
        assertEquals(File(store.folder, name), store.existingFile(name))
        assertNull(store.existingFile("missing.png"))
    }

    @Test
    fun aStoreWithNothingSavedListsNothing() {
        assertEquals(emptyList(), store.list())
    }

    @Test
    fun aSaveLeavesNoTemporaryFileBehind() {
        val store = store
        val name = store.save(png, "123456-2001")
        assertEquals(listOf(name), store.list())
        assertEquals(listOf(name), store.folder.list().orEmpty().toList())
    }

    @Test
    fun aPortraitThatCantBeSavedNamesTheCharacterAndNeverAPath() {
        File(base, "Portraits").writeText("a file where the folder should be")
        val error = assertFailsWith<PortraitError> { store.save(png, "123456-2001") }
        assertEquals("Saving the portrait for 123456-2001", error.operation)
        assertTrue(error.failure.startsWith("the file can't be written ("), error.failure)
        assertFalse(error.message.orEmpty().contains(base.path))
    }

    @Test
    fun aPortraitThatCantBeLoadedOrRemovedIsReported() {
        val store = store
        File(store.folder, "inside").mkdirs()
        File(store.folder, "inside/file").writeText("x")
        assertEquals("Loading the portrait inside", assertFailsWith<PortraitError> { store.load("inside") }.operation)
        val error = assertFailsWith<PortraitError> { store.remove("inside") }
        assertEquals("Removing the portrait inside", error.operation)
        assertEquals("the file can't be removed (DirectoryNotEmptyException)", error.failure)
    }

    @Test
    fun theUnderFolderIsPortraits() {
        assertEquals(File(base, "Portraits"), PortraitStore.under(base).folder)
        assertNotNull(PortraitStore.under(base).file("a.png"))
    }
}

/** The adoption tests of `PortraitStoreTests.swift`: a portrait that came from elsewhere, already scaled. */
class PortraitAdoptionTest {
    @TempDir
    lateinit var base: File

    private val store get() = PortraitStore(File(base, "Portraits"))

    @Test
    fun adoptsAPortraitUnderItsNameOnce() {
        val store = store
        val incoming = File(base, "incoming.png")
        incoming.writeBytes(byteArrayOf(1, 2, 3))
        assertNull(store.existingFile("123456-2001-abc.png"))
        store.adopt(incoming, "123456-2001-abc.png")
        incoming.writeBytes(byteArrayOf(9))
        store.adopt(incoming, "123456-2001-abc.png")
        val kept = assertNotNull(store.existingFile("123456-2001-abc.png"))
        assertContentEquals(byteArrayOf(1, 2, 3), kept.readBytes())
        store.adopt(incoming, "")
    }

    @Test
    fun aMissingFileCantBeAdopted() {
        val error = assertFailsWith<PortraitError> { store.adopt(File("/no/such/file.png"), "x.png") }
        assertEquals("Keeping the portrait x.png", error.operation)
        assertFalse(error.message.orEmpty().contains("/no/such"))
    }

    @Test
    fun aNameThatIsNotAPlainFileNameIsNoPortrait() {
        val store = PortraitStore(File("/Portraits"))
        for (name in listOf("", "..", "../settings.json", "a/b.png", "a\u0000.png", " a.png")) {
            assertNull(store.file(name), name)
            assertNull(store.existingFile(name), name)
            assertNull(store.load(name), name)
        }
        assertEquals(File("/Portraits/123456-2001-sample.png"), store.file("123456-2001-sample.png"))
    }

    /** The name is read back from a file, and an outdated picture is deleted by it. */
    @Test
    fun aNameOutsideThePortraitsFolderIsNeverRemovedOrWritten() {
        val store = PortraitStore(File(base, "Portraits"))
        store.folder.mkdirs()
        val other = File(base, "wealth.json").apply { writeText("x") }
        for (name in listOf("../wealth.json", other.path, "x/../../wealth.json")) store.remove(name)
        assertTrue(other.exists())
        store.adopt(other, "../copy.png")
        assertFalse(File(base, "copy.png").exists())
    }
}
