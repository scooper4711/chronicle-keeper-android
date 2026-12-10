package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterLevel
import io.github.scooper4711.chroniclekeeper.record.progress.XPText
import java.text.BreakIterator

/**
 * The texts the browser's views compose, word for word as the Swift composes them. The fixed labels ("Characters",
 * "Not Matched", "Leave the Demo") are shown as they are, so they go to the app module's string resources.
 */
object BrowserText {
    /** The detail with no character selected, when the roster is empty (`CharacterBrowser.detail`). */
    const val NO_CHARACTERS = "Refresh to read your characters from paizo.com."

    /** The detail with no character selected, when there are characters to pick. */
    const val PICK_A_CHARACTER = "Pick a character in the sidebar."

    /** What the ID card is called when the Summary tab's button doesn't say (`OrganizedPlayCardSheet`'s caller). */
    const val DEFAULT_CARD_TITLE = "Organized Play"

    /** The ID card sheet's title: "Your Venture-Captain Card"; "Your Organized Play Card" for no title. */
    fun cardSheetTitle(title: String?): String = "Your ${title ?: DEFAULT_CARD_TITLE} Card"

    /** "Lv 5 · 7/12 XP" (`LevelSummary`). */
    fun levelLine(level: CharacterLevel): String =
        "Lv ${level.level} \u00B7 ${XPText.of(level.xpIntoLevel)}/${XPText.of(level.xpPerLevel)} XP"

    /** The "Not Matched" line for the sessions of no character (`CharacterSidebar`). */
    fun unmatchedSessions(count: Int): String = "$count sessions belong to no character on your Summary tab"

    /** The "Not Matched" line for a boon whose character name names no character, or more than one. */
    fun unmatchedBoon(boon: Boon): String =
        "Boon ${boon.name} for ${boon.characterName}: no single character has that name"

    /**
     * The letters a portrait without a picture shows (`PortraitView`): the first letter of each of the name's first
     * two words, or "?" for a name without any. Words are split at spaces only, as the Swift splits them. The Swift
     * takes each word's first `Character`, a whole grapheme; a `BreakIterator` is the nearest Java 8 has.
     */
    fun initials(name: String): String {
        val letters = name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { firstLetter(it) }
        return letters.ifEmpty { "?" }
    }

    private fun firstLetter(word: String): String {
        val graphemes = BreakIterator.getCharacterInstance()
        graphemes.setText(word)
        return word.substring(0, graphemes.next())
    }
}
