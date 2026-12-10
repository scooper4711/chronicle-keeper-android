package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** Sheets that come or go while the app is running, which the store finds when it looks again (#19). */
class ChronicleArrivalTest {
    @TempDir
    lateinit var base: File

    private val number = "123456-2001"
    private val session = SessionFactory.session()
    private val sheet = "%PDF-1.4".toByteArray()
    private val library get() = ChronicleLibrary(File(base, "chronicles"))

    private suspend fun CoroutineScope.readStore(): CharacterStore {
        val store = store()
        store.refresh()
        store.useChronicleLibrary(library)
        return store
    }

    private val sheetFile: File get() = library.file(number, session)

    @Test
    fun aSheetFromAnotherDeviceShowsOnceTheStoreLooksAgain() = storeTest { scope ->
        val store = scope.readStore()
        library.save(sheet, sheetFile)
        assertNull(store.chronicleFiles.value[session.id])
        store.locateChronicleFiles()
        assertEquals(sheetFile, store.chronicleFiles.value[session.id])
    }

    @Test
    fun aSheetRemovedOnAnotherDeviceGoesOnceTheStoreLooksAgain() = storeTest { scope ->
        library.save(sheet, sheetFile)
        val store = scope.readStore()
        assertEquals(sheetFile, store.chronicleFiles.value[session.id])
        sheetFile.delete()
        store.locateChronicleFiles()
        assertNull(store.chronicleFiles.value[session.id])
    }
}
