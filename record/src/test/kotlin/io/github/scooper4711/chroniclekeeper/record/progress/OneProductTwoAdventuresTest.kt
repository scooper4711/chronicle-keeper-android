package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.record
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.session
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * One product can hold several adventures, each with its own Chronicle (R2.12): a box's two halves. The Swift suite's
 * `whoCanPlayListsTheHalvesApart` needs `AdventureCatalog` (`port-notes.tsv`); `aRetitledScenarioIsStillOneAdventure`
 * asks the catalog entry's `isSameAdventure` there, and is run here through the history, which is what counts.
 */
class OneProductTwoAdventuresTest {
    private val box = "Sample Starter Box (Remastered Edition) - Sample Starter Box: Trouble Under Sample Town"

    private fun half(title: String, day: Int) = session(title, day, isGameMaster = true, productID = "sample-box")

    /** GM credit for the Upper Dungeon, then for the Lower Dungeon. */
    @Test
    fun theBeginnerBoxsHalvesAreTwoAdventures() {
        val record = record(listOf(half("$box - Upper Dungeon", 1), half("$box - Lower Dungeon", 2)))
        assertTrue(record.sessions.all { it.duplicate == null && it.counts })
    }

    @Test
    fun oneHalfTwiceIsARepeat() {
        val record = record(listOf(half("$box - Upper Dungeon", 1), half("$box - Upper Dungeon", 2)))
        assertEquals(1, record.sessions.count { it.duplicate != null })
    }

    @Test
    fun aRetitledScenarioIsStillOneAdventure() {
        val record = record(
            listOf(
                session("#6-03: Sample Title", day = 1, productID = "same"),
                session("#6-03: Sample Title (Remastered)", day = 2, productID = "same")
            )
        )
        assertEquals(listOf(true, false), record.sessions.reversed().map { it.counts })
    }
}
