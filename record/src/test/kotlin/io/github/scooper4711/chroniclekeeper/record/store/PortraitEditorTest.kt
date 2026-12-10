package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/**
 * The store's part of the Swift suite `PortraitEditorTests`. The app module decodes and scales a picture, so the
 * editor is handed a PNG's bytes, which here are made up. Pasting and Demiplane wait (see `port-notes.tsv`).
 */
class PortraitEditorTest {
    @TempDir
    lateinit var base: File

    private val number = "123456-2001"
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())

    private fun fileName(store: CharacterStore): String = store.settings(number).portraitFileName

    @Test
    fun aNewPortraitRemovesTheOldFile() = storeTest { scope ->
        val store = scope.store()
        val portraits = PortraitStore(File(base, "portraits"))
        val editor = PortraitEditor(number, store, portraits)
        editor.save(png)
        val old = fileName(store)
        assertNotNull(portraits.existingFile(old))
        editor.save(png)
        assertNull(portraits.existingFile(old))
        assertNotNull(portraits.existingFile(fileName(store)))
        editor.remove()
        assertTrue(fileName(store).isEmpty())
    }

    @Test
    fun aPortraitThatCantBeSavedShowsAnErrorAndKeepsTheOldOne() = storeTest { scope ->
        val store = scope.store()
        val blocked = File(base, "blocked").apply { writeText("a file where the folder goes") }
        val editor = PortraitEditor(number, store, PortraitStore(blocked))
        editor.save(png)
        assertTrue(fileName(store).isEmpty())
        assertNotNull(store.errorMessage.value)
    }
}
