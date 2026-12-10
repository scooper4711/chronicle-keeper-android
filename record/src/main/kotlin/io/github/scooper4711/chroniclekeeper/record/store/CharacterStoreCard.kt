package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardSource
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The player's Organized Play ID card: downloaded on each refresh, trimmed to the card and kept with the account.

/**
 * Starts downloading the card on each refresh, from paizo.com or a stand-in. `trim` crops the card's PDF to the card,
 * or hands it back as it was: the Swift's `OrganizedPlayCardTrimmer.trim`, which the app module supplies, as it needs
 * a PDF library. It runs away from the store's thread.
 */
fun CharacterStore.useCardSource(source: OrganizedPlayCardSource, trim: (ByteArray) -> ByteArray) {
    cardSource = source
    cardTrimmer = trim
}

internal fun CharacterStore.loadCard() {
    mutableCardPDF.value = attempt { repository.loadCard() }
}

/**
 * Downloads the card the refresh found, trims it and keeps it. The card kept before stays when the Summary tab
 * has no button or the site hands over no PDF, and a card that arrives after the user signed out is dropped.
 */
internal suspend fun CharacterStore.downloadCard() {
    val source = cardSource ?: return
    val link = snapshot?.card ?: return
    val signOutsBefore = signOuts
    try {
        val pdf = source.cardPDF(link) ?: return
        if (signOuts != signOutsBefore) return
        // Drawing and scanning the page takes a moment: off the store's thread, so the window doesn't stall. The
        // Swift's `Task.detached`; the one place the store moves work to another thread itself.
        val trim = cardTrimmer
        val card = withContext(Dispatchers.Default) { trim(pdf) }
        if (signOuts != signOutsBefore) return
        repository.saveCard(card)
        mutableCardPDF.value = card
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        mutableErrorMessage.value = FailureMessage.text(error)
    }
}
