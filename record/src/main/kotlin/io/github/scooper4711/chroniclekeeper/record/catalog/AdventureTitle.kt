package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.parsing.PageText.SPACE
import java.text.Normalizer
import java.util.Locale

/**
 * Compares the names adventures go by, which the Sessions tab and a catalog spell differently.
 *
 * This is the Swift `AdventureTitle` of `Catalog/AdventureCatalog.swift`, ported whole because `DuplicateCredits`
 * compares adventures by it. The rest of that file (`AdventureEntry`, `AdventureCatalog`) comes with the catalog
 * package, which keeps this file.
 *
 * Swift counts and splits characters as people see them. A name key holds only letters and digits once its accents
 * are folded away, so counting code points gives the same numbers.
 */
internal object AdventureTitle {
    internal const val SHORTEST_NAME_INSIDE_ANOTHER = 12

    /** Words that say what kind of product it is, or that one spelling has and another leaves out. */
    private val fillerWords: Set<String> = setOf(
        "pathfinder", "starfinder", "society", "scenario", "adventure", "intro", "to", "the",
        "pfs", "pfs1", "pfs2", "sfs", "sfs1", "sfs2", "2ed"
    )

    private val apostrophePattern = Regex("['\u2019]")

    /** "#7-01" or "7–01": the number is compared as the code, not as part of the name. */
    private val seasonCodePattern = Regex("#?\\p{Nd}+[-\u2013]\\p{Nd}+")

    /** " - [PaizoCon 2024] …" to the end of the title. */
    private val eventPattern = Regex("$SPACE+-$SPACE+\\[.*\$")

    private val accentPattern = Regex("\\p{M}+")

    /** Starfinder Society's first season as paizo.com writes it out: "Starfinder Society Scenario #1-10: …". */
    private val longStarfinderPrefix = Regex("^Starfinder Society (?:Scenario )?(?=(?:Special )?#)")

    /**
     * The title as the app shows it. paizo.com wrote Starfinder Society's first season out in full ("Starfinder
     * Society Scenario #1-10: Rites of Rekindling"), where every other adventure starts at its code ("#6-03: …",
     * "Special #6-99: …"); shown that way, it matches the rest. Only for showing: what is stored and matched keeps
     * paizo.com's title.
     */
    fun shown(title: String): String = title.replaceFirst(longStarfinderPrefix, "")

    /**
     * Whether two titles name one adventure: the same words, or one title's words inside the other's, as in
     * "Adventure: Battle for Sample Port" and "Free RPG Day: Battle for Sample Port". A short name has to match
     * whole, so that "Abduction" isn't found inside a longer title.
     */
    fun isSameName(first: String, second: String): Boolean = isSameKey(nameKey(first), nameKey(second))

    /** The same, for two titles' name keys. */
    fun isSameKey(first: String, second: String): Boolean {
        val keys = listOf(first, second).sortedBy { it.codePointCount(0, it.length) }
        if (keys[0].isEmpty()) return false
        val isLongEnough = keys[0].codePointCount(0, keys[0].length) >= SHORTEST_NAME_INSIDE_ANOTHER
        return keys[0] == keys[1] || (isLongEnough && keys[1].contains(keys[0]))
    }

    /**
     * The words that name the adventure, run together: "Intro to the Year of Sample Sparks" on the Sessions tab
     * and "#7-01: Intro: Year of Sample Sparks" in a catalog both become "yearofsamplesparks".
     */
    fun nameKey(title: String): String {
        val folded = fold(withoutEvent(title))
            .replace(apostrophePattern, "")
            .replace(seasonCodePattern, " ")
        return words(folded).filter { it !in fillerWords }.joinToString("")
    }

    /**
     * The title without the event it was played at. The Sessions tab titles a convention's session "#2-00: Sample
     * Title - [Sample Con 2024] PFS(2ed) #2-00: Sample Title"; the event is no part of the adventure's name, and is
     * never sent to a catalog.
     */
    fun withoutEvent(title: String): String = title.replace(eventPattern, "")

    /** Lower case with the accents taken off, as Swift's case and diacritic insensitive folding does. */
    private fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(accentPattern, "").lowercase(Locale.ROOT)

    /** The runs of letters and digits, as Swift's `split` gives them: no empty ones. */
    private fun words(text: String): List<String> {
        val found = mutableListOf<String>()
        val current = StringBuilder()
        text.codePoints().forEach { point ->
            if (isLetterOrNumber(point)) {
                current.appendCodePoint(point)
            } else if (current.isNotEmpty()) {
                found.add(current.toString())
                current.setLength(0)
            }
        }
        if (current.isNotEmpty()) found.add(current.toString())
        return found
    }

    private fun isLetterOrNumber(point: Int): Boolean {
        if (Character.isLetter(point)) return true
        val type = Character.getType(point)
        return type == Character.DECIMAL_DIGIT_NUMBER.toInt() || type == Character.LETTER_NUMBER.toInt() ||
            type == Character.OTHER_NUMBER.toInt()
    }
}
