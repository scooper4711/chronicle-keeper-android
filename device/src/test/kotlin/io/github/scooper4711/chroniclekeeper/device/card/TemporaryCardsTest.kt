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
    private val startedAt = 1_000_000L

    @AfterTest
    fun removeTheFolder() {
        cache.deleteRecursively()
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
    fun aMissingFolderIsNoFailure() {
        TemporaryCards.sweep(File(cache, "gone"), startedAt)
    }

    private fun file(name: String, modified: Long): File =
        File(cache, name).also { it.writeText("x"); it.setLastModified(modified) }
}
