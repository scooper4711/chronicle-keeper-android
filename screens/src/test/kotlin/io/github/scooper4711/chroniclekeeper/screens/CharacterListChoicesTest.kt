package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterSort
import io.github.scooper4711.chroniclekeeper.record.roster.LevelEnds
import io.github.scooper4711.chroniclekeeper.screens.CharacterListChoices.Companion.HIDDEN_GAMES
import io.github.scooper4711.chroniclekeeper.screens.CharacterListChoices.Companion.HIGHEST
import io.github.scooper4711.chroniclekeeper.screens.CharacterListChoices.Companion.LOWEST
import io.github.scooper4711.chroniclekeeper.screens.CharacterListChoices.Companion.SORT
import kotlin.test.Test
import kotlin.test.assertEquals

/** The list's choices as the Swift's `AppStorage` keeps them: its keys and forms, and what can't be read. */
class CharacterListChoicesTest {
    private fun stored(sort: String? = null, hidden: String? = null, ends: Pair<Int, Int>? = null) =
        MemoryChoiceStore().apply {
            sort?.let { setText(SORT, it) }
            hidden?.let { setText(HIDDEN_GAMES, it) }
            ends?.let { (lowest, highest) -> setNumber(LOWEST, lowest).also { setNumber(HIGHEST, highest) } }
        }

    private fun read(store: ChoiceStore): ListChoices = CharacterListChoices(store).choices.value

    @Test
    fun readsTheSwiftsSavedForms() {
        val choices = read(stored(sort = "lastPlayed", hidden = "PFS2,SFS1", ends = 3 to 9))
        assertEquals(ListChoices(CharacterSort.LastPlayed, setOf("PFS2", "SFS1"), LevelEnds(3, 9)), choices)
        assertEquals(ListChoices(), read(MemoryChoiceStore()))
    }

    @Test
    fun writesTheSwiftsSavedForms() {
        val store = MemoryChoiceStore()
        val choices = CharacterListChoices(store)
        choices.sortBy(CharacterSort.Level)
        choices.setShown(Campaign.Starfinder1, isShown = false)
        choices.setShown(Campaign.Pathfinder1, isShown = false)
        choices.setLowest(5)
        assertEquals("level", store.text(SORT))
        assertEquals("PFS1,SFS1", store.text(HIDDEN_GAMES))
        assertEquals(5 to 0, store.number(LOWEST) to store.number(HIGHEST))
        choices.setShown(Campaign.Pathfinder1, isShown = true)
        assertEquals("SFS1", store.text(HIDDEN_GAMES))
        assertEquals(setOf("SFS1"), read(store).hiddenGames)
    }

    @Test
    fun whatCantBeReadIsTheDefault() {
        assertEquals(CharacterSort.Number, read(stored(sort = "3")).sort)
        assertEquals(CharacterSort.Number, read(stored(sort = "LastPlayed")).sort)
        for (ends in listOf(9 to 3, 0 to 21, -1 to 5, 25 to 0)) {
            assertEquals(LevelEnds(), read(stored(ends = ends)).ends, ends.toString())
        }
        assertEquals(LevelEnds(0, 20), read(stored(ends = 0 to 20)).ends)
        assertEquals(setOf("PFS2"), read(stored(hidden = ",PFS2,")).hiddenGames)
    }

    @Test
    fun showingAllKeepsTheSort() {
        val choices = CharacterListChoices(stored(sort = "name", hidden = "PFS2", ends = 3 to 9))
        choices.clear()
        assertEquals(ListChoices(sort = CharacterSort.Name), choices.choices.value)
    }
}
