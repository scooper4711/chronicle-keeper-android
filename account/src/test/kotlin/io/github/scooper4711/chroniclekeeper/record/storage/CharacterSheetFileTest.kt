package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/**
 * A character's sheet as a file (R3.3, #82). The tests of its Swift suite that run on the store, or on iCloud's
 * placeholders, are not here (see `port-notes.tsv`).
 */
class CharacterSheetFileTest {
    @TempDir
    lateinit var base: File

    private val added = Instant.parse("2026-03-01T10:00:00Z")
    private val hero = UnreportedFactory.HERO
    private val friend = UnreportedFactory.FRIEND
    private val pdf = "%PDF-1.4 a sheet".toByteArray()
    private val json = """{"name":"Sample Hero"}""".toByteArray()

    private fun library() = ChronicleLibrary(File(base, "chronicles"), Clock.fixed(added, ZoneOffset.UTC))

    private fun sheetOf(name: String, at: Instant?) =
        CharacterSheetFile(File(base, name), CharacterSheetFile.Kind.Pdf, at)

    @Test
    fun aFileIsAPDFOrAFoundryExport() {
        for ((name, kind) in listOf(
            "Sample Hero.pdf" to CharacterSheetFile.Kind.Pdf,
            "fvtt-Actor-sample.JSON" to CharacterSheetFile.Kind.FoundryExport
        )) {
            assertEquals(kind, CharacterSheetFile.Kind.of(name), name)
        }
    }

    @Test
    fun anyOtherFileIsNeither() {
        assertNull(CharacterSheetFile.Kind.of("Sample Hero.txt"))
    }

    @Test
    fun aSavedFileIsTheCharactersSheet() {
        val library = library()
        library.saveCharacterSheet(pdf, "Sample Hero.pdf", hero)
        val sheet = assertNotNull(library.characterSheet(hero))
        assertEquals("Sample Hero.pdf", sheet.name)
        assertEquals(CharacterSheetFile.Kind.Pdf, sheet.kind)
        assertNotNull(sheet.addedAt)
        val path = sheet.file.path.replace(File.separatorChar, '/')
        assertTrue(path.endsWith("123456-2001/Character Sheet/Sample Hero.pdf"), path)
        assertContentEquals(pdf, sheet.file.readBytes())
        assertNull(library.characterSheet(friend))
    }

    @Test
    fun aNewFileTakesTheOldOnesPlace() {
        val library = library()
        library.saveCharacterSheet(pdf, "Sample Hero.pdf", hero)
        library.saveCharacterSheet(json, "fvtt-Actor-sample.json", hero)
        val sheet = assertNotNull(library.characterSheet(hero))
        assertEquals(CharacterSheetFile.Kind.FoundryExport, sheet.kind)
        assertEquals(listOf("fvtt-Actor-sample.json"), library.characterSheetFolder(hero).list().orEmpty().toList())
    }

    @Test
    fun aFileOfAnotherKindIsRefused() {
        val error = assertFailsWith<RepositoryError> { library().saveCharacterSheet(pdf, "Sample Hero.txt", hero) }
        assertEquals("Keeping the character sheet Sample Hero.txt", error.operation)
        assertEquals("it is neither a PDF nor a Foundry export (JSON)", error.failure)
    }

    @Test
    fun aLinkIsNamedByItsSite() {
        for ((link, site) in listOf(
            "https://pathbuilder2e.com/launch.html?build=123" to "Pathbuilder",
            "https://app.demiplane.com/nexus/pathfinder2e/character-sheet/abc" to "Demiplane",
            "https://www.example.org/sheet" to "example.org"
        )) {
            assertEquals(site, CharacterSheetSite.name(link), link)
        }
    }

    // Tests of the port's own.

    @Test
    fun theFilesKindIsTheLastExtensionOfItsLastPart() {
        assertEquals(CharacterSheetFile.Kind.Pdf, CharacterSheetFile.Kind.of("a.b.pdf"))
        assertEquals(CharacterSheetFile.Kind.Pdf, CharacterSheetFile.Kind.of("folder.json/a.PDF"))
        assertNull(CharacterSheetFile.Kind.of(".pdf"))
        // A name of dots before the extension is no sheet, as in the Apple app (chronicle-keeper 793015e).
        assertNull(CharacterSheetFile.Kind.of("..pdf"))
        assertNull(CharacterSheetFile.Kind.of("folder/..pdf"))
        assertNull(CharacterSheetFile.Kind.of("pdf"))
        assertNull(CharacterSheetFile.Kind.of("a.pdf."))
        assertNull(CharacterSheetFile.Kind.of("a.pdf.txt"))
        assertEquals("PDF", CharacterSheetFile.Kind.Pdf.displayName)
        assertEquals("Foundry export", CharacterSheetFile.Kind.FoundryExport.displayName)
    }

    @Test
    fun aSavedSheetSaysWhenItWasAddedByTheClock() {
        val sheet = library().saveCharacterSheet(pdf, "Sample Hero.pdf", hero)
        assertEquals(added, sheet.addedAt)
        assertEquals("Sample Hero.pdf", sheet.name)
    }

    @Test
    fun aSheetIsKeptUnderASafeName() {
        val library = library()
        val sheet = library.saveCharacterSheet(pdf, " Sample: Hero.pdf", hero)
        assertEquals("Sample- Hero.pdf", sheet.name)
        assertEquals("Sample- Hero.pdf", assertNotNull(library.characterSheet(hero)).name)
    }

    @Test
    fun filesOfOtherKindsInTheFolderAreNotTheSheet() {
        val library = library()
        val folder = library.characterSheetFolder(hero)
        folder.mkdirs()
        File(folder, "notes.txt").writeText("not a sheet")
        assertNull(library.characterSheet(hero))
        library.saveCharacterSheet(pdf, "Sample Hero.pdf", hero)
        assertEquals(listOf("Sample Hero.pdf"), folder.list().orEmpty().toList())
    }

    @Test
    fun theSheetAddedLastIsTheCharactersSheet() {
        val early = sheetOf("b.pdf", added)
        val late = sheetOf("c.pdf", added.plusSeconds(1))
        assertEquals(late, CharacterSheetFile.lastAdded(listOf(late, early)))
        assertEquals(late, CharacterSheetFile.lastAdded(listOf(early, late)))
        assertNull(CharacterSheetFile.lastAdded(emptyList()))
    }

    @Test
    fun ofSheetsAddedAtTheSameMomentTheFirstNameWinsAndOneWithoutADateLoses() {
        val a = sheetOf("a.pdf", added)
        val b = sheetOf("b.pdf", added)
        val undated = sheetOf("0.pdf", null)
        assertEquals(a, CharacterSheetFile.lastAdded(listOf(b, a)))
        assertEquals(a, CharacterSheetFile.lastAdded(listOf(a, b)))
        assertEquals(b, CharacterSheetFile.lastAdded(listOf(undated, b)))
        assertEquals(undated, CharacterSheetFile.lastAdded(listOf(sheetOf("1.pdf", null), undated)))
    }

    @Test
    fun aSheetCanBeRemovedAndRemovingNoneDoesNothing() {
        val library = library()
        library.removeCharacterSheet(hero)
        library.saveCharacterSheet(pdf, "Sample Hero.pdf", hero)
        library.saveCharacterSheet(json, "fvtt-Actor-sample.json", friend)
        library.removeCharacterSheet(hero)
        assertNull(library.characterSheet(hero))
        assertNotNull(library.characterSheet(friend))
    }

    @Test
    fun aSheetThatCantBeSavedNamesTheFileAndNeverAPath() {
        val library = library()
        val blocked = library.characterSheetFolder(hero)
        blocked.parentFile.mkdirs()
        blocked.writeText("a file where the folder should be")
        val error = assertFailsWith<RepositoryError> { library.saveCharacterSheet(pdf, "Sample Hero.pdf", hero) }
        assertEquals("Keeping the character sheet Sample Hero.pdf", error.operation)
        assertTrue(error.failure.startsWith("the file can't be written ("), error.failure)
        assertTrue(!error.message.orEmpty().contains(base.path))
    }

    @Test
    fun aLinkIsNamedByItsSiteWhateverItsShape() {
        val names = listOf(
            "https://forge-vtt.com/game" to "Foundry",
            "https://my.foundryvtt.com/x" to "Foundry",
            "https://Player:secret@WWW.Example.org:8080/path?q=1#top" to "example.org",
            "https://example.org?x=1" to "example.org",
            "example.org/sheet.pdf" to "sheet.pdf",
            "file:///sheets/Sample%20Hero.pdf" to "Sample%20Hero.pdf",
            "" to ""
        )
        for ((link, site) in names) assertEquals(site, CharacterSheetSite.name(link), link)
    }

    @Test
    fun aNameTooLongForAFileIsCutInItsStemAndStaysTheCharactersSheet() {
        val library = library()
        library.saveCharacterSheet(pdf, "Sample Hero.pdf", hero)
        val saved = library.saveCharacterSheet(pdf, "s".repeat(200) + ".PDF", hero)

        assertEquals("s".repeat(116) + ".PDF", saved.name)
        assertEquals(saved.file, library.characterSheet(hero)?.file)
        assertEquals(listOf(saved.name), library.characterSheetFolder(hero).list()?.toList())
    }

    @Test
    fun aNameWhoseStemOrEndIsLostInCleaningStaysASheet() {
        val names = mapOf(
            " .pdf" to "File.pdf", ". .json" to "File.json",
            "sheet.pdf/" to "sheet.pdf", "Sample Hero.PDF//" to "Sample Hero.PDF", "a/b:c.json" to "a-b-c.json"
        )
        for ((given, kept) in names) {
            val library = library()
            val saved = library.saveCharacterSheet(pdf, given, hero)

            assertEquals(kept, saved.name, given)
            assertEquals(saved.file, library.characterSheet(hero)?.file, given)
            assertEquals(listOf(kept), library.characterSheetFolder(hero).list()?.toList(), given)
        }
    }
}
