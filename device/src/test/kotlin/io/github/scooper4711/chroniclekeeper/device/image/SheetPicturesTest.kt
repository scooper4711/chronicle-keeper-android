package io.github.scooper4711.chroniclekeeper.device.image

import io.github.scooper4711.chroniclekeeper.device.card.TemporaryCards
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

/** The photo's file: where it is, and that it is gone afterward, whatever came of it. */
class SheetPicturesTest {
    private val cache: File = Files.createTempDirectory("cache").toFile()

    @AfterTest
    fun removeTheFolder() {
        cache.deleteRecursively()
    }

    @Test
    fun aPhotoBecomesAPdfAndIsDeletedBeforeThePdfIsMade() = runTest {
        var file: File? = null
        val pictures = SheetPictures(cache) { photo ->
            assertEquals(false, file?.exists())
            photo + 9
        }
        file = photoIn(pictures)
        assertContentEquals(byteArrayOf(1, 2, 9), pictures.taken(file))
    }

    @Test
    fun theFileIsWhereTheProviderServesItAndTheSweepLooks() {
        val file = photoIn(SheetPictures(cache))
        assertEquals(File(cache, "Sheet Pictures"), file.parentFile)
        TemporaryCards.sweep(cache, file.lastModified() + TemporaryCards.PICTURE_GRACE_MILLIS + 1)
        assertFalse(file.exists())
    }

    @Test
    fun aCameraThatWroteNothingMakesNoPdf() = runTest {
        val pictures = SheetPictures(cache) { error("there is no photo to make a PDF of") }
        val file = photoIn(pictures, bytes = byteArrayOf())
        assertEquals(0, pictures.taken(file).size)
        assertFalse(file.exists())
        assertEquals(0, pictures.taken(file).size)
    }

    @Test
    fun aPageThatGoesAwayLeavesNoPhotoBehind() = runTest {
        val pictures = SheetPictures(cache) { it }
        val file = photoIn(pictures)
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            coroutineContext[kotlinx.coroutines.Job]?.cancel()
            pictures.taken(file)
        }
        job.cancelAndJoin()
        assertFalse(file.exists())
    }

    @Test
    fun aFolderThatCantBeMadeGivesNoFile() {
        val notAFolder = File(cache, "a file").apply { writeText("") }
        assertNull(SheetPictures(notAFolder).newFile())
    }

    private fun photoIn(pictures: SheetPictures, bytes: ByteArray = byteArrayOf(1, 2)): File {
        val file = checkNotNull(pictures.newFile())
        assertTrue(file.exists())
        return file.apply { writeBytes(bytes) }
    }
}
