package io.github.scooper4711.chroniclekeeper.record.networking

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RefreshProgressTest {
    @Test
    fun theShareAnsweredGrowsWithEachAnswer() {
        val progress = RefreshProgress()
        assertEquals(0.0, progress.fraction)
        progress.expect(4)
        progress.received()
        assertEquals(0.25, progress.fraction)
        progress.expect(4)
        progress.received()
        assertEquals(0.25, progress.fraction)
    }

    @Test
    fun moreAnswersThanExpectedFillTheBarAndNoMore() {
        val progress = RefreshProgress()
        progress.expect(1)
        progress.received()
        progress.received()
        assertEquals(2, progress.expected)
        assertEquals(1.0, progress.fraction)
    }

    @Test
    fun aResetStartsOver() {
        val progress = RefreshProgress()
        progress.expect(3)
        progress.received()
        progress.reset()
        assertTrue(progress.expected == 0 && progress.answered == 0)
    }

    @Test
    fun theStateFollowsEachChange() {
        val progress = RefreshProgress()
        progress.expect(2)
        progress.received()
        assertEquals(RequestCount(expected = 2, answered = 1), progress.state.value)
        assertEquals(0.5, progress.state.value.fraction)
    }
}
