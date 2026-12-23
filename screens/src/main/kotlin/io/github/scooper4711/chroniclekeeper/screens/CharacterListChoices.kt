package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterFilter
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterSort
import io.github.scooper4711.chroniclekeeper.record.roster.LevelEnds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where the character list's choices are kept, in the Swift's saved forms: the device's preferences, or memory for the
 * demo. The app's preferences live in `app`, so `screens` stays free of Android. A value saved as another type reads
 * as missing.
 */
interface ChoiceStore {
    fun text(key: String): String?

    fun number(key: String): Int?

    fun setText(key: String, text: String)

    fun setNumber(key: String, number: Int)
}

/** Choices kept only while the app runs: the demo's, so a game hidden in the demo stays shown in the user's list. */
class MemoryChoiceStore : ChoiceStore {
    private val texts = mutableMapOf<String, String>()
    private val numbers = mutableMapOf<String, Int>()

    override fun text(key: String): String? = texts[key]

    override fun number(key: String): Int? = numbers[key]

    override fun setText(key: String, text: String) {
        texts[key] = text
    }

    override fun setNumber(key: String, number: Int) {
        numbers[key] = number
    }
}

/** The list's sort, the games hidden and the two ends of the levels kept (R3.10). The search isn't kept. */
data class ListChoices(
    val sort: CharacterSort = CharacterSort.Number,
    /** By `Campaign.shortName`. */
    val hiddenGames: Set<String> = emptySet(),
    val ends: LevelEnds = LevelEnds()
) {
    fun filter(searchText: String): CharacterFilter = CharacterFilter(searchText, hiddenGames, ends.range)

    /** A game is hidden or the levels are limited: the menu's icon says so. */
    val isNarrowing: Boolean
        get() = filter("").isNarrowing
}

/**
 * The list's choices, kept in `store` under the Swift's `AppStorage` keys and forms (`CharacterListChoices`): the sort
 * by its raw value, the hidden games' short names sorted and joined by commas, each end a number with 0 open. What
 * can't be read is the default: an unknown sort is by number, and ends outside 1 to 20, or a lowest above a highest,
 * are both open.
 */
class CharacterListChoices(private val store: ChoiceStore) {
    // Each change reads the choices and writes them in several steps: one at a time, from whichever thread.
    private val lock = Any()

    private val mutableChoices = MutableStateFlow(read())
    val choices: StateFlow<ListChoices> = mutableChoices.asStateFlow()

    fun sortBy(sort: CharacterSort) = change { it.copy(sort = sort) }

    fun setShown(game: Campaign, isShown: Boolean) = change {
        it.copy(hiddenGames = if (isShown) it.hiddenGames - game.shortName else it.hiddenGames + game.shortName)
    }

    fun setLowest(level: Int) = change { it.copy(ends = it.ends.withLowest(level)) }

    fun setHighest(level: Int) = change { it.copy(ends = it.ends.withHighest(level)) }

    /** Shows every game and level again; the sort stays, as in the Swift. */
    fun clear() = change { it.copy(hiddenGames = emptySet(), ends = LevelEnds()) }

    private fun change(make: (ListChoices) -> ListChoices) = synchronized(lock) { save(make(choices.value)) }

    private fun save(changed: ListChoices) {
        store.setText(SORT, changed.sort.savedName)
        store.setText(HIDDEN_GAMES, changed.hiddenGames.sorted().joinToString(","))
        store.setNumber(LOWEST, changed.ends.lowest)
        store.setNumber(HIGHEST, changed.ends.highest)
        mutableChoices.value = changed
    }

    private fun read(): ListChoices {
        val saved = store.text(SORT)
        val sort = CharacterSort.entries.firstOrNull { it.savedName == saved } ?: CharacterSort.Number
        val hidden = store.text(HIDDEN_GAMES).orEmpty().split(",").filter { it.isNotEmpty() }.toSet()
        return ListChoices(sort, hidden, ends(store.number(LOWEST) ?: 0, store.number(HIGHEST) ?: 0))
    }

    private fun ends(lowest: Int, highest: Int): LevelEnds {
        val levels = 0..LevelEnds.LEVELS.last
        val isReadable = lowest in levels && highest in levels && (lowest == 0 || highest == 0 || lowest <= highest)
        return if (isReadable) LevelEnds(lowest, highest) else LevelEnds()
    }

    companion object {
        const val SORT = "characters.sort"
        const val HIDDEN_GAMES = "characters.hiddenGames"
        const val LOWEST = "characters.levels.lowest"
        const val HIGHEST = "characters.levels.highest"
    }
}
