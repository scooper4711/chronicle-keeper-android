package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.parsing.BoonsPageParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

private const val BASE = "https://paizo.com"
private val pdfBytes = "%PDF-1.4 a boon".toByteArray()

/** The boon library, on a plain folder; its iCloud test is left out (A1.6). */
class BoonLibraryTest {
    @TempDir
    lateinit var base: File

    private fun boons(vararg rewards: String): List<Boon> = rewards.map { reward ->
        Boon(
            BoonFields(
                characterName = "Sample Hero", name = "Sample Boon",
                downloadURL = "$BASE/b?character=c&reward=$reward"
            )
        )
    }

    @Test
    fun filesGoInAFolderPerCharacterNamedAfterTheBoon() {
        val library = BoonLibrary(File("/Boons"))
        val boons = BoonsPageParser.boons(Fixture.text("boons"), BASE)
        val urls = library.fileURLs(boons)
        // The fixture's own character and boon (its second one), read from the parsed page.
        val boon = boons[1]
        assertEquals("Envoy's Alliance Gear", boon.name)
        assertEquals(File("/Boons/${boon.characterName}/Envoy's Alliance Gear.pdf"), urls[boon.id])
    }

    @Test
    fun boonsWithTheSameNameGetTheirRewardKey() {
        val names = BoonLibrary(File(BASE)).fileURLs(boons("r1", "r2")).values.map { it.name }.toSet()
        assertEquals(setOf("Sample Boon (r1).pdf", "Sample Boon (r2).pdf"), names)
    }

    @Test
    fun namesAreSafeForFiles() {
        for ((name, expected) in listOf("A/B: C" to "A-B- C", " ..Hidden. " to "Hidden", "" to "Boon")) {
            assertEquals(expected, BoonLibrary.fileName(name), name)
        }
    }

    @Test
    fun savesAndFindsAFile() {
        val library = BoonLibrary(File(base, "boons"))
        val file = File(library.folder, "Sample Hero/Sample Boon.pdf")
        assertFalse(library.hasFile(file))
        library.save(pdfBytes, file)
        assertTrue(library.hasFile(file))
        assertContentEquals(pdfBytes, file.readBytes())
    }

    @Test
    fun standardFallsBackToALocalFolderWithoutICloud() {
        assertEquals(File(base, "Boons"), BoonLibrary.under(base).folder)
    }

    // Tests of the port's own.

    @Test
    fun aNameOfNothingIsFiledAsBoon() {
        val library = BoonLibrary(File("/Boons"))
        val empty = Boon(BoonFields(characterName = " .. ", name = "", downloadURL = "$BASE/b?character=c&reward=r1"))
        assertEquals(File("/Boons/Boon/Boon.pdf"), library.fileURLs(listOf(empty)).getValue(empty.id))
    }

    @Test
    fun aNameThatIsFileItselfBecomesBoonAsInTheSwift() {
        assertEquals("Boon", BoonLibrary.fileName("File"))
        assertEquals("File 2", BoonLibrary.fileName("File 2"))
    }

    @Test
    fun twoBoonsWithOneNameAndNoKeysUseTheNameAsTheKey() {
        // Without character and reward keys in the link the boon's ID is "character/name", whose last part is the name.
        val twins = listOf("", "other").map {
            Boon(BoonFields(characterName = "Sample Hero", name = "Sample Boon", summary = it))
        }
        val names = BoonLibrary(File("/Boons")).fileURLs(twins).values.map { it.name }
        assertEquals(listOf("Sample Boon (Sample Boon).pdf"), names)
    }

    @Test
    fun aSaveThatCantBeMadeNamesTheBoonAndNeverAPath() {
        val library = BoonLibrary(File(base, "boons"))
        val blocked = File(library.folder, "blocked")
        library.save(pdfBytes, blocked)
        val error = assertFailsWith<RepositoryError> { library.save(pdfBytes, File(blocked, "Sample Boon.pdf")) }
        assertEquals("Saving the boon Sample Boon", error.operation)
        assertFalse(error.message.orEmpty().contains(base.path))
    }

    @Test
    fun aSaveLeavesNoTemporaryFileBehind() {
        val library = BoonLibrary(File(base, "boons"))
        val file = File(library.folder, "Sample Hero/Sample Boon.pdf")
        library.save(pdfBytes, file)
        library.save("a newer copy".toByteArray(), file)
        assertEquals(listOf(file.name), file.parentFile.list().orEmpty().toList())
    }
}
