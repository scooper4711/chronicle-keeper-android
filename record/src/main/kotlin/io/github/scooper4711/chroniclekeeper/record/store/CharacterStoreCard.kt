package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardSource
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// The player's Organized Play ID card: downloaded on each refresh, trimmed to the card and kept with the account.

/**
 * Starts downloading the card on each refresh, from paizo.com or a stand-in. `trim` crops the card's PDF to the card,
 * or hands it back as it was: the Swift's `OrganizedPlayCardTrimmer.trim`, which the app module supplies, as it needs
 * a PDF library. It runs away from the store's thread.
 */
fun CharacterStore.useCardSource(source: OrganizedPlayCardSource, trim: suspend (ByteArray) -> ByteArray) {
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
        // Drawing and scanning the page takes a moment. The Swift moves it off the main actor here
        // (`Task.detached`); the trimmer the app gives does the same itself, so the store names no thread.
        val card = cardTrimmer(pdf)
        if (signOuts != signOutsBefore) return
        repository.saveCard(card)
        mutableCardPDF.value = card
    } catch (error: Exception) {
        currentCoroutineContext().ensureActive()
        mutableErrorMessage.value = FailureMessage.text(error)
    }
}
