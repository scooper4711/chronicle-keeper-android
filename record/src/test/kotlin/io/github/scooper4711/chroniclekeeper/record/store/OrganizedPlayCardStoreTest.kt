package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardSource
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** Hands out the same PDF each time, or nothing. */
private class FixedCardSource(private val pdf: ByteArray?) : OrganizedPlayCardSource {
    override suspend fun cardPDF(link: OrganizedPlayCardLink): ByteArray? = pdf
}

/**
 * Stands for the app module's trimmer, which needs a PDF library: it marks the PDF it was given as trimmed. The
 * Swift's tests trim a drawn Letter page; the trimming itself is the app module's to test.
 */
internal fun markTrimmed(pdf: ByteArray): ByteArray = pdf + " trimmed".toByteArray()

private val keptCard = "%PDF kept".toByteArray()

/** The Organized Play ID card, downloaded on each refresh and kept with the account. */
class OrganizedPlayCardStoreTest {
    @TempDir
    lateinit var base: File

    private fun CoroutineScope.store(repository: CharacterRepository, hasCard: Boolean = true): CharacterStore {
        val card = OrganizedPlayCardLink("Venture-Captain", "https://example.com/card.pdf").takeIf { hasCard }
        val fetched = SnapshotFactory.snapshot().copy(card = card)
        return CharacterStore(repository, this, { fetched })
    }

    @Test
    fun aRefreshKeepsTheTrimmedCard() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val store = scope.store(repository)
        val pdf = "%PDF a letter page with the card".toByteArray()
        store.useCardSource(FixedCardSource(pdf), ::markTrimmed)
        store.refresh()
        val card = assertNotNull(store.cardPDF.value)
        assertFalse(card.contentEquals(pdf))
        assertContentEquals(card, repository.loadCard())
        assertEquals("Venture-Captain", store.cardTitle.value)
    }

    /**
     * Titles change ("Venture-Agent" to "Venture-Captain"), so a refresh fetches the card again even with one saved.
     */
    @Test
    fun aRefreshReplacesACardKeptBefore() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveCard(keptCard)
        val store = scope.store(repository)
        store.load()
        store.useCardSource(FixedCardSource("%PDF a letter page".toByteArray()), ::markTrimmed)
        store.refresh()
        assertFalse(keptCard.contentEquals(store.cardPDF.value))
        assertContentEquals(store.cardPDF.value, repository.loadCard())
    }

    @Test
    fun aCardKeptBeforeStaysWhenTheSiteHandsOverNone() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveCard(keptCard)
        val store = scope.store(repository)
        store.load()
        store.useCardSource(FixedCardSource(null), ::markTrimmed)
        store.refresh()
        assertContentEquals(keptCard, store.cardPDF.value)
    }

    @Test
    fun aSummaryWithoutTheButtonAsksForNoCard() = storeTest { scope ->
        val store = scope.store(InMemoryCharacterRepository(), hasCard = false)
        store.useCardSource(FixedCardSource("%PDF".toByteArray()), ::markTrimmed)
        store.refresh()
        assertNull(store.cardPDF.value)
    }

    @Test
    fun signingOutForgetsTheCard() = storeTest { scope ->
        val repository = FileCharacterRepository(File(base, "card"))
        val store = scope.store(repository)
        store.useCardSource(FixedCardSource("%PDF card".toByteArray())) { it }
        store.refresh()
        assertContentEquals("%PDF card".toByteArray(), repository.loadCard())
        store.signOut()
        assertNull(store.cardPDF.value)
        assertNull(repository.loadCard())
        assertNull(repository.loadSnapshot())
    }
}

/** Signs the store out while it is asked for the card, as a user can while a refresh downloads it. */
private class SigningOutCardSource : OrganizedPlayCardSource {
    var store: CharacterStore? = null

    override suspend fun cardPDF(link: OrganizedPlayCardLink): ByteArray? {
        store?.signOut()
        return "%PDF card".toByteArray()
    }
}

/** Signing out while a refresh waits on the network keeps nothing of the account it read. */
class SignOutDuringRefreshTest {
    @TempDir
    lateinit var base: File

    @Test
    fun aCardThatArrivesAfterSigningOutIsNotKept() = storeTest { scope ->
        val repository = FileCharacterRepository(File(base, "sign-out"))
        val fetched = SnapshotFactory.snapshot()
            .copy(card = OrganizedPlayCardLink("Organized Play", "https://example.com/card.pdf"))
        val store = CharacterStore(repository, scope, { fetched })
        val source = SigningOutCardSource()
        source.store = store
        store.useCardSource(source) { it }
        store.refresh()
        assertNull(store.cardPDF.value)
        assertNull(repository.loadCard())
        assertNull(repository.loadSnapshot())
    }

    @Test
    fun anAccountReadWhileSigningOutIsNotSaved() = storeTest { scope ->
        val repository = FileCharacterRepository(File(base, "sign-out"))
        var store: CharacterStore? = null
        store = CharacterStore(repository, scope, {
            store?.signOut()
            SnapshotFactory.snapshot()
        })
        val signingOut = assertNotNull(store)
        signingOut.refresh()
        assertNull(repository.loadSnapshot())
        assertEquals(true, signingOut.roster.value.characters.isEmpty())
        assertNull(signingOut.lastRefresh.value)
    }
}
