package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import java.text.Collator
import java.text.Normalizer
import java.time.Instant
import java.util.Locale

/** How the characters of each game are ordered in the list (R3.10). `savedName` is the Swift's raw value. */
enum class CharacterSort(val savedName: String, val displayName: String) {
    /** paizo.com's order: by character number. */
    Number("number", "Character Number"),
    Name("name", "Name"),

    /** Highest level first. */
    Level("level", "Level"),

    /** The most recent session first; a character who never played comes last. */
    LastPlayed("lastPlayed", "Last Played");

    /** The order of two characters. Ties go by character number, so it never depends on how paizo.com listed them. */
    fun comparator(): Comparator<CharacterRecord> {
        val byNumber = Comparator<CharacterRecord> { first, second -> NaturalOrder().compare(first.id, second.id) }
        val first: Comparator<CharacterRecord> = when (this) {
            Number -> byNumber
            Name -> NaturalOrder().let { order -> Comparator { one, two -> order.compare(one.name, two.name) } }
            Level -> compareByDescending { it.level.level }
            LastPlayed -> compareByDescending { it.lastPlayed ?: Instant.MIN }
        }
        return first.thenComparing(byNumber)
    }
}

/**
 * Which characters the list shows (R3.10): those whose name or number holds the search text, in the games not
 * hidden, at a level in the range.
 */
data class CharacterFilter(
    val searchText: String = "",
    /** The games turned off, by `Campaign.shortName`. */
    val hiddenGames: Set<String> = emptySet(),
    /** Null shows every level. */
    val levels: LevelRange? = null
) {
    /** True when a game is hidden or the levels are limited: what the filter menu's icon shows. */
    val isNarrowing: Boolean
        get() = hiddenGames.isNotEmpty() || levels != null

    fun shows(campaign: Campaign): Boolean = campaign.shortName !in hiddenGames

    fun shows(record: CharacterRecord): Boolean =
        shows(record.campaign) && (levels?.contains(record.level.level) ?: true) && matchesSearch(record)

    /** Case and accents don't count in a name, as the Swift's `localizedStandardContains`; the number is as typed. */
    private fun matchesSearch(record: CharacterRecord): Boolean {
        val text = searchText.trim()
        return text.isEmpty() || folded(text) in folded(record.name) || text in record.id
    }
}

/**
 * The two ends of the level filter as the menu sets them (R3.10): 0 is an open end ("Any"). Choosing an end past the
 * other pulls the other along, so the end just chosen shows what was chosen.
 */
data class LevelEnds(val lowest: Int = 0, val highest: Int = 0) {
    /** Null when both ends are open; an open end is level 1 or 20. */
    val range: LevelRange?
        get() {
            if (lowest == 0 && highest == 0) return null
            val low = if (lowest > 0) lowest else LEVELS.first
            return LevelRange(lowest = low, highest = if (highest > 0) highest else LEVELS.last)
        }

    fun withLowest(level: Int): LevelEnds =
        LevelEnds(level, if (level > 0 && highest in 1 until level) level else highest)

    fun withHighest(level: Int): LevelEnds = LevelEnds(if (level > 0 && lowest > level) level else lowest, level)

    companion object {
        val LEVELS = 1..20
    }
}

/** One game's characters in the list. */
data class CharacterSection(val campaign: Campaign, val characters: List<CharacterRecord>)

/** The games' sections in list order, each sorted and filtered; a game left without characters has none. */
fun CharacterRoster.sections(sort: CharacterSort, filter: CharacterFilter): List<CharacterSection> {
    val order = sort.comparator()
    return campaigns.mapNotNull { campaign ->
        val shown = characters(campaign).filter(filter::shows).sortedWith(order)
        if (shown.isEmpty()) null else CharacterSection(campaign, shown)
    }
}

/** The day of the character's most recent session, or null when no session has a day. */
val CharacterRecord.lastPlayed: Instant?
    get() = sessions.mapNotNull { it.date.day }.maxOrNull()

/**
 * Text read as the Swift's `localizedStandardCompare` reads it: runs of digits as numbers ("123456-701" before
 * "123456-1001"), the rest by the device's collation, case aside. A device's collation may place an accented name a
 * little differently from the JVM's that the tests run on.
 */
private class NaturalOrder : Comparator<String> {
    private val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }

    override fun compare(first: String, second: String): Int {
        val one = runs(first)
        val two = runs(second)
        for (index in 0 until minOf(one.size, two.size)) {
            val order = compareRuns(one[index], two[index])
            if (order != 0) return order
        }
        return one.size.compareTo(two.size)
    }

    private fun compareRuns(first: String, second: String): Int =
        if (first[0] in DIGITS && second[0] in DIGITS) {
            first.toBigInteger().compareTo(second.toBigInteger())
        } else {
            collator.compare(first, second)
        }

    private fun runs(text: String): List<String> = RUN.findAll(text).map { it.value }.toList()

    companion object {
        private val RUN = Regex("[0-9]+|[^0-9]+")
        private val DIGITS = '0'..'9'
    }
}

/** Without case or accents, the same in every language: "Ámara" holds "ama". */
private fun folded(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "").lowercase(Locale.ROOT)

private val MARKS = Regex("\\p{Mn}+")
