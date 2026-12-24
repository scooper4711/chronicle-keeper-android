package io.github.scooper4711.chroniclekeeper.adventures

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The wordings Paizo has used are in `AdventureClassifierTest`, as in the Apple app; here is one of each pattern. */
class AdventureLevelsTest {
    @Test
    fun readsEachWayALevelIsWorded() {
        val cases = mapOf(
            "designed for 1st- through 4th-level characters" to LevelRange(1, 4),
            "designed for Levels 7\u201311 (subtiers 7\u20138 and 10\u201311)" to LevelRange(7, 11),
            "for 12th level characters" to LevelRange(12, 12),
            "designed for level 5 pregenerated characters" to LevelRange(5, 5)
        )
        for ((text, range) in cases) assertEquals(range, AdventureLevels.inText(text), text)
        assertNull(AdventureLevels.inText("A Starfinder adventure"))
    }

    @Test
    fun aRangeReadsBackFromItsOwnWords() {
        for (range in listOf(LevelRange(3, 7), LevelRange(1, 1))) {
            assertEquals(range, AdventureLevels.inText(range.summaryText))
        }
    }

    @Test
    fun aRangeTakesItsLevelsInEitherOrder() {
        val range = LevelRange(7, 3)
        assertEquals(LevelRange(3, 7), range)
        assertTrue(range.contains(3) && range.contains(7))
        assertFalse(range.contains(2) || range.contains(8))
        assertEquals("Levels 3\u20137", range.displayText)
        assertEquals("3\u20137", range.shortText)
        assertEquals("Level 1" to "1", LevelRange(1, 1).displayText to LevelRange(1, 1).shortText)
    }
}
