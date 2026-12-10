package io.github.scooper4711.chroniclekeeper.record.card

import kotlinx.serialization.Serializable

/**
 * The Summary tab's "Download Your … Card" button, which hands over the player's Organized Play ID card as a PDF.
 *
 * Only this type is here so far; the rest of the Swift file (`OrganizedPlayCard.swift`) comes with the card's package.
 * It is saved with the account (`AccountSnapshot`).
 */
@Serializable
data class OrganizedPlayCardLink(
    /** What the button calls the card: "Venture-Captain", "Organized Play" and so on. */
    val title: String,
    /** The link to the card's PDF, as text. */
    val downloadURL: String
)
