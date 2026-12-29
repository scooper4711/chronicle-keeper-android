package io.github.scooper4711.chroniclekeeper.device.card

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TemporaryCardsTest {
    private val cache: File = Files.createTempDirectory("cache").toFile()
    private val startedAt = 10_000_000_000L
    private val graceEnd = startedAt - TemporaryCards.PICTURE_GRACE_MILLIS

    @AfterTest
    fun removeTheFolder() {
        cache.deleteRecursively()
    }

    @Test
    fun aCopyThatIsDoneWithIsDeleted() {
        val sheet = file("sheet-confirming1.pdf", startedAt)
        TemporaryCards.discard(sheet)
        assertFalse(sheet.exists())
        TemporaryCards.discard(sheet)
        assertFalse(sheet.exists())
    }

    @Test
    fun aCopyThatCantBeDeletedIsEmptied() {
        val sheet = file("sheet-confirming2.pdf", startedAt).apply { writeText("made-up sheet") }
        assertTrue(cache.setWritable(false))
        try {
            TemporaryCards.discard(sheet)
        } finally {
            cache.setWritable(true)
        }
        assertEquals("", sheet.readText())
    }

    @Test
    fun whatCanBeNeitherDeletedNorEmptiedStopsNothing() {
        val folder = File(cache, "sheet-confirming3.pdf").apply { mkdirs() }
        val inside = File(folder, "kept").apply { writeText("") }
        TemporaryCards.discard(folder)
        assertTrue(inside.exists())
    }

    @Test
    fun copiesLeftByAnEarlierRunAreDeleted() {
        val trimmer = file("card123.pdf", startedAt - 1)
        val view = file("card-view456.pdf", startedAt - 1)
        val sheet = file("sheet-confirming789.pdf", startedAt - 1)
        TemporaryCards.sweep(cache, startedAt)
        assertFalse(trimmer.exists())
        assertFalse(view.exists())
        assertFalse(sheet.exists())
    }

    @Test
    fun aCopyThisRunIsUsingStays() {
        val fresh = file("card789.pdf", startedAt)
        TemporaryCards.sweep(cache, startedAt)
        assertTrue(fresh.exists())
    }

    @Test
    fun otherFilesAndFoldersStay() {
        val other = file("boon.pdf", startedAt - 1)
        val notAPdf = file("card123.tmp", startedAt - 1)
        val folder = File(cache, "card-folder.pdf").also { it.mkdir(); it.setLastModified(startedAt - 1) }
        val demo = File(cache, "Demo Boons").also { it.mkdir() }
        TemporaryCards.sweep(cache, startedAt)
        assertEquals(listOf(true, true, true, true), listOf(other, notAPdf, folder, demo).map(File::exists))
    }

    @Test
    fun aPhotoOfASheetLeftByAnEarlierRunIsDeletedButOnlyFromItsFolder() {
        val folder = File(cache, TemporaryCards.PICTURE_FOLDER).also { it.mkdir() }
        val old = file("${TemporaryCards.PICTURE_FOLDER}/sheet-picture123.jpg", graceEnd - 1)
        val fresh = file("${TemporaryCards.PICTURE_FOLDER}/sheet-picture456.jpg", startedAt)
        val other = file("${TemporaryCards.PICTURE_FOLDER}/portrait.jpg", graceEnd - 1)
        val outside = file("sheet-picture789.jpg", startedAt - 1)
        TemporaryCards.sweep(cache, startedAt)
        assertEquals(listOf(false, true, true, true), listOf(old, fresh, other, outside).map(File::exists))
        assertTrue(folder.isDirectory)
    }

    @Test
    fun aPhotoTakenJustBeforeTheStartIsSparedForTheCameraToHandOver() {
        val grace = TemporaryCards.PICTURE_GRACE_MILLIS
        val folder = "${TemporaryCards.PICTURE_FOLDER}/"
        File(cache, TemporaryCards.PICTURE_FOLDER).mkdir()
        val justInside = file("${folder}sheet-picture1.jpg", startedAt - grace)
        val justOutside = file("${folder}sheet-picture2.jpg", startedAt - grace - 1)
        TemporaryCards.sweep(cache, startedAt)
        assertTrue(justInside.exists())
        assertFalse(justOutside.exists())
    }

    @Test
    fun aMissingFolderIsNoFailure() {
        TemporaryCards.sweep(File(cache, "gone"), startedAt)
    }

    private fun file(name: String, modified: Long): File =
        File(cache, name).also { it.writeText("x"); it.setLastModified(modified) }
}
