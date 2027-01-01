package io.github.scooper4711.chroniclekeeper.adventures

import io.github.scooper4711.chroniclekeeper.adventures.ChronicleNumbers.Entry
import io.github.scooper4711.chroniclekeeper.adventures.ChronicleNumbers.Entry.Known
import io.github.scooper4711.chroniclekeeper.adventures.ChronicleNumbers.Entry.NoChronicle
import io.github.scooper4711.chroniclekeeper.adventures.ChronicleNumbers.Entry.Open
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Counting Chronicles and settling a day's order by their numbers, on plain values: the Swift's tests, one for one. */
class ChronicleNumbersTest {
    private data class Played(val name: String, val number: Int? = null, val day: Int = 1)

    private fun counted(vararg entries: Entry): List<Int?> = ChronicleNumbers.counting(entries.toList())

    // Counting

    @Test
    fun withoutAKnownNumberTheCountStartsAtOne() = assertEquals(listOf<Int?>(1, 2, 3), counted(Open, Open, Open))

    @Test
    fun theCountGoesOnFromAKnownNumber() = assertEquals(listOf<Int?>(6, 7, 8), counted(Known(6), Open, Open))

    @Test
    fun aRepeatWithoutAChronicleHasNoNumber() = assertEquals(listOf(1, null, 2), counted(Open, NoChronicle, Open))

    @Test
    fun aCountedNumberLeavesOutOneThatIsKnownLater() =
        assertEquals(listOf<Int?>(1, 3, 4, 2), counted(Open, Open, Open, Known(2)))

    @Test
    fun aLowKnownNumberDoesNotStartTheCountAgain() =
        assertEquals(listOf<Int?>(9, 3, 10), counted(Known(9), Known(3), Open))

    @Test
    fun twoKnownNumbersThatAreEqualBothStay() = assertEquals(listOf<Int?>(4, 4, 5), counted(Known(4), Known(4), Open))

    /** Every mix of known and open over five Chronicles. */
    @Test
    fun countedNumbersOnlyRiseAndNeverEqualAKnownOne() {
        val choices = listOf(Open, NoChronicle, Known(1), Known(2), Known(4))
        var lists = listOf(emptyList<Entry>())
        repeat(5) { lists = lists.flatMap { list -> choices.map { list + it } } }
        assertEquals(3_125, lists.size)
        for (list in lists) {
            val numbers = ChronicleNumbers.counting(list)
            val counted = list.zip(numbers).filter { it.first == Open }.map { it.second!! }
            val known = list.zip(numbers).filter { it.first != Open }.mapNotNull { it.second }
            assertEquals(counted.distinct().sorted(), counted, "$list")
            assertTrue(counted.none { it in known }, "$list")
        }
    }

    /** What is known of a number: typed beats all, even for a repeat; else the count, for a Chronicle earned. */
    @Test
    fun anEntryIsKnownOrOpenOrNone() {
        assertEquals(Known(7), Entry.of(7, isEarned = true))
        assertEquals(Known(7), Entry.of(7, isEarned = false))
        assertEquals(Open, Entry.of(null, isEarned = true))
        assertEquals(NoChronicle, Entry.of(null, isEarned = false))
    }

    // One day's order

    /** The settled order, with "<6" after a session that the numbers put behind Chronicle 6. */
    private fun settled(vararg sessions: Played): String =
        ChronicleNumbers.settling(sessions.toList(), day = { it.day }, number = { it.number })
            .joinToString(" ") { it.session.name + (it.movedAfter?.let { number -> "<$number" } ?: "") }

    @Test
    fun withoutNumbersADayStaysAsItWas() = assertEquals("A B C", settled(Played("A"), Played("B"), Played("C")))

    @Test
    fun twoNumberedSessionsSwapPlacesAndTheLaterSaysWhy() =
        assertEquals("B A<6", settled(Played("A", 7), Played("B", 6)))

    @Test
    fun numbersThatAgreeWithTheOrderSayNothing() = assertEquals("A B", settled(Played("A", 6), Played("B", 7)))

    @Test
    fun oneNumberAloneMovesNothing() = assertEquals("A B", settled(Played("A"), Played("B", 1)))

    /** By number C comes before A; by level A comes before B, and B before C. */
    @Test
    fun numbersAndLevelsThatGoInACircleStillGiveOneOrder() =
        assertEquals("C B A<4", settled(Played("A", 5), Played("B"), Played("C", 4)))

    @Test
    fun equalNumbersKeepTheOrderTheyCameIn() =
        assertEquals("C A<2 B", settled(Played("A", 3), Played("B", 3), Played("C", 2)))

    @Test
    fun aNumberNeverMovesASessionToAnotherDay() =
        assertEquals("A B", settled(Played("A", 9), Played("B", 1, day = 2)))

    @Test
    fun noSessionsSettleToNone() = assertEquals("", settled())
}
