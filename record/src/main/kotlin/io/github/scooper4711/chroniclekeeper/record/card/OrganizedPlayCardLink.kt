package io.github.scooper4711.chroniclekeeper.record.card

import kotlinx.serialization.Serializable

/**
 * The Summary tab's "Download Your … Card" button, which hands over the player's Organized Play ID card as a PDF.
 *
 * The rest of the Swift file (`OrganizedPlayCard.swift`) is `OrganizedPlayCardSource`, and `OrganizedPlayCardText`,
 * which is left out: Android reads no text from a PDF before Android 15, so the card's number comes from the
 * account's character numbers (`screens/PlayerNumber`). The link is saved with the account (`AccountSnapshot`).
 */
@Serializable
data class OrganizedPlayCardLink(
    /** What the button calls the card: "Venture-Captain", "Organized Play" and so on. */
    val title: String,
    /** The link to the card's PDF, as text. */
    val downloadURL: String
)
