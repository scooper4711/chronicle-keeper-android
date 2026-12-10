package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster

/**
 * What the player's Organized Play ID card needs of the store (`OrganizedPlayCardSheet`, `OrganizedPlayCardView`):
 * the trimmed card's PDF, what paizo.com calls the card, and the player's number, which tapping the card copies.
 *
 * The PDF is compared by identity, as a `ByteArray` is: a new download is a new array and a new state, and the
 * same bytes seen again (the roster changed, not the card) are the same state, so the card is not drawn again.
 */
class CardState(
    /** The card's trimmed PDF; null before a refresh has read it. */
    val pdf: ByteArray? = null,
    /** What the Summary tab's button calls the card: "Venture-Captain", "Organized Play" and so on; null for none. */
    val title: String? = null,
    /**
     * The player's number; null when it can't be told, and the card is then only a picture. The Swift reads it from
     * the card's own text, which Android can't read before Android 15: see `PlayerNumber`.
     */
    val playerNumber: String? = null
) {
    /** The sheet's title (`OrganizedPlayCardSheet`): "Your Venture-Captain Card", or "Your Organized Play Card". */
    val sheetTitle: String
        get() = BrowserText.cardSheetTitle(title)

    override fun equals(other: Any?): Boolean =
        other is CardState && pdf === other.pdf && title == other.title && playerNumber == other.playerNumber

    override fun hashCode(): Int = 31 * (31 * System.identityHashCode(pdf) + title.hashCode()) + playerNumber.hashCode()

    companion object {
        /** The card as the store has it now, with the number its roster's characters give. */
        fun of(pdf: ByteArray?, title: String?, roster: CharacterRoster) =
            CardState(pdf, title, PlayerNumber.of(roster))
    }
}

/**
 * The player's Organized Play number, from the account's character numbers: each is `<player>-<character>`
 * ("123456-2001"). The Swift reads it from the ID card's own text (`ID #123456`), but `PdfRenderer` has no text before
 * Android 15 and nothing is read from a PDF here, so the number is the part every character's number has in common.
 */
object PlayerNumber {
    /**
     * The part before the first dash of every character's number when it is the same for all and made of digits; null
     * for no character, for two players' numbers (an account's characters should share one) and for a number without
     * a dash or digits.
     */
    fun of(roster: CharacterRoster): String? {
        val players = roster.characters.map { it.id.substringBefore('-', missingDelimiterValue = "") }.toSet()
        val player = players.singleOrNull() ?: return null
        return player.takeIf { it.isNotEmpty() && it.all { digit -> digit in '0'..'9' } }
    }
}
