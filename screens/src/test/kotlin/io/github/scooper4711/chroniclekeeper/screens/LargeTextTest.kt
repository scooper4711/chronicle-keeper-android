package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What changes at the largest font sizes, and that nothing does below them. */
class LargeTextTest {
    @Test
    fun partsStackFromOneAndAHalfTimesTheText() {
        assertFalse(LargeText.stacks(1f))
        assertFalse(LargeText.stacks(1.3f))
        assertTrue(LargeText.stacks(1.5f))
        assertTrue(LargeText.stacks(2f))
    }

    @Test
    fun theRoomForTextShrinksOnlyAtTheLargestSizes() {
        assertEquals(312, LargeText.room(312, 1f))
        assertEquals(312, LargeText.room(312, 1.3f))
        assertEquals(208, LargeText.room(312, 1.5f))
        assertEquals(156, LargeText.room(312, 2f))
    }

    @Test
    fun aPhoneAtTheLargestTextHasOneReputationTileInARow() {
        assertEquals(3, ReputationState.columns(LargeText.room(312, 1f)))
        assertEquals(1, ReputationState.columns(LargeText.room(312, 2f)))
    }

    @Test
    fun aTabletAtTheLargestTextHasNoColumns() {
        assertTrue(AdventuresState.isWide(LargeText.room(960, 1f)))
        assertFalse(AdventuresState.isWide(LargeText.room(960, 2f)))
        assertFalse(LedgerColumns.fit(LargeText.room(960, 2f)))
        assertFalse(PageColumns.isWide(LargeText.room(960, 2f)))
    }
}
