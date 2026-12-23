package io.github.scooper4711.chroniclekeeper.bundle

import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** What stops a build: each part of the sample taken away or changed, one at a time. */
class BundleCheckTest {
    @TempDir
    lateinit var folder: File

    private val icons = BundleCheck.ICONS

    @BeforeTest
    fun layOutTheSample() {
        File("sample").copyRecursively(folder)
        val skins = File("../kit/skins/src/test/resources/tabletop-kit/skin-format.json")
        skins.copyTo(File(folder, BundleCheck.SKINS))
    }

    private fun problems() = BundleCheck(folder).problems()

    private fun change(path: String, from: String, to: String) = File(folder, path).run {
        val text = readText()
        check(from in text) { "$path has no $from" }
        writeText(text.replace(from, to))
    }

    @Test
    fun theSampleIsShippedButNeverInARelease() {
        assertEquals(emptyList(), problems())
        assertEquals(listOf("A release must not ship the sample"), BundleCheck(folder).problems(isRelease = true))
        change(BundleCheck.MANIFEST, "\"sample\": true,", "")
        assertEquals(emptyList(), BundleCheck(folder).problems(isRelease = true))
    }

    @Test
    fun anotherLayoutIsRefusedNamingBothNumbers() {
        change(BundleCheck.MANIFEST, "\"layout\": 1", "\"layout\": 2")
        assertEquals(listOf("The bundle's layout is 2; this app reads 1"), problems())
        change(BundleCheck.MANIFEST, "\"layout\": 2", "\"other\": 2")
        assertEquals(listOf("The bundle's layout is null; this app reads 1"), problems())
    }

    @Test
    fun anotherSkinsFormatIsRefusedNamingBothNumbers() {
        change(BundleCheck.MANIFEST, "\"skinsFormat\": 1", "\"skinsFormat\": 2")
        assertEquals(listOf("The bundle's skins are in format 2; this app reads 1"), problems())
    }

    @Test
    fun aFolderWithoutAReadableManifestIsNoBundle() {
        val expected = listOf("$folder has no readable manifest.json")
        for (text in listOf("not JSON", "[]")) {
            File(folder, BundleCheck.MANIFEST).writeText(text)
            assertEquals(expected, problems())
        }
        File(folder, BundleCheck.MANIFEST).delete()
        assertEquals(expected, problems())
    }

    @Test
    fun itemsThatCannotBeReadOrCountedAreRefused() {
        change(BundleCheck.ITEMS, "\"sf2e\"", "\"another game\"")
        assertEquals(
            listOf(
                "${BundleCheck.ITEMS} is missing, unreadable or empty",
                "${BundleCheck.ITEMS} has 0 items; manifest.json says otherwise"
            ),
            problems()
        )
        File(folder, BundleCheck.ITEMS).delete()
        assertEquals(2, problems().size)
    }

    @Test
    fun itemsWithoutALicenseAreRefused() {
        val expected = listOf("${BundleCheck.LICENSES} has no license for the items")
        File(folder, BundleCheck.LICENSES).listFiles().orEmpty().forEach { it.writeText("") }
        assertEquals(expected, problems())
        File(folder, BundleCheck.LICENSES).deleteRecursively()
        assertEquals(expected, problems())
    }

    @Test
    fun anIconMissingOrOfAnotherKindIsCounted() {
        File(folder, "$icons/sample-ring.webp").delete()
        assertEquals(listOf("1 of 2 icons are missing or not WebP"), problems())
        File(folder, "$icons/sample-square.webp").writeText("RIFF, but no picture")
        assertEquals(listOf("2 of 2 icons are missing or not WebP"), problems())
    }

    @Test
    fun anIconTableThatNamesNothingIsRefused() {
        val expected = listOf(
            "$icons/item-icons.tsv is missing or names no icons",
            "item-icons.tsv names 0 icons; manifest.json says otherwise"
        )
        File(folder, "$icons/item-icons.tsv").writeText("item\trexard\ticon\n")
        assertEquals(expected, problems())
        File(folder, "$icons/item-icons.tsv").delete()
        assertEquals(expected, problems())
    }

    @Test
    fun skinsTheReaderRefusesAreRefused() {
        val skins = File(folder, BundleCheck.SKINS)
        skins.writeText("{\"format\": 3}")
        assertTrue(problems().single().startsWith("${BundleCheck.SKINS} can't be read: "))
        skins.delete()
        assertEquals(listOf("${BundleCheck.SKINS} is missing"), problems())
    }
}
