package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What waits here from the suite of the chronicle sheets added before paizo.com lists their sessions (R1.14). */
class UnreportedSessionTest {
    /** paizo.com hands a reward out only for a session it has. */
    @Test
    fun itEarnsNoRewardToClaim() {
        val unreported = UnreportedFactory.roster(
            sheets = mapOf("a" to UnreportedFactory.reading(code = "6-03")), sessions = emptyList()
        ).characters[0]
        assertTrue(RewardFactory.eligibility().claimable(unreported, emptyList()).isEmpty())
        val reported = RewardFactory.record(playing = listOf("#6-03: Sample Scenario 3"))
        assertEquals(1, RewardFactory.eligibility().claimable(reported, emptyList()).size)
    }
}
