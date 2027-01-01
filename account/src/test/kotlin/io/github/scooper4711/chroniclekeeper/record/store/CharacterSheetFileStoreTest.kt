package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.record.storage.characterSheet
import io.github.scooper4711.chroniclekeeper.record.storage.saveCharacterSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The store's part of the Swift suite `CharacterSheetFileTests`: a character's sheet as a link or a file, whichever
 * was given last (R3.3, #82). The library's part is `storage/CharacterSheetFileTest`.
 */
class CharacterSheetFileStoreTest : UnreportedStoreTesting() {
    private val json = """{"name":"Sample Hero"}""".toByteArray()

    private fun account() = AccountBox(listOf(SessionFactory.session()))

    @Test
    fun attachingAFileTakesTheLinksPlace() = storeTest { scope ->
        val store = scope.store(account())
        store.update(hero) { it.copy(characterSheetLink = "https://pathbuilder2e.com/launch.html?build=1") }
        assertTrue(store.attachCharacterSheet(json, "sample.json", hero))
        assertTrue(store.settings(hero).characterSheetLink.isEmpty())
        assertEquals(CharacterSheetFile.Kind.FoundryExport, store.characterSheetFiles.value[hero]?.kind)
    }

    @Test
    fun aLinkTakesTheFilesPlace() = storeTest { scope ->
        val library = library()
        val store = scope.store(account(), library)
        store.attachCharacterSheet(pdf, "Sample Hero.pdf", hero)
        store.useCharacterSheetLink("https://app.demiplane.com/x", hero)
        assertNull(store.characterSheetFiles.value[hero])
        assertNull(library.characterSheet(hero))
        assertEquals("https://app.demiplane.com/x", store.settings(hero).characterSheetLink)
    }

    @Test
    fun aFileAddedOnAnotherDeviceIsFound() = storeTest { scope ->
        val library = library()
        val store = scope.store(account(), library)
        library.saveCharacterSheet(pdf, "Sample Hero.pdf", hero)
        store.locateChronicleFiles()
        assertEquals("Sample Hero.pdf", store.characterSheetFiles.value[hero]?.name)
        assertTrue(store.removeCharacterSheet(hero))
        assertNull(store.characterSheetFiles.value[hero])
    }

    @Test
    fun aFileOfAnotherKindShowsAnError() = storeTest { scope ->
        val store = scope.store(account())
        assertFalse(store.attachCharacterSheet(pdf, "Sample Hero.txt", hero))
        val message = store.errorMessage.value.orEmpty()
        assertTrue(message.contains("neither a PDF nor a Foundry export"), message)
    }

    @Test
    fun withoutALibraryNoSheetIsAttachedOrRemoved() = storeTest { scope ->
        val store = store { account().value }
        store.refresh()
        assertFalse(store.attachCharacterSheet(pdf, "Sample Hero.pdf", hero))
        assertFalse(store.removeCharacterSheet(hero))
        store.useCharacterSheetLink("https://app.demiplane.com/x", hero)
        assertEquals("https://app.demiplane.com/x", store.settings(hero).characterSheetLink)
    }
}
