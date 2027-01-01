package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The test of the Swift `KnownChronicleNumberTests` that needs the demo account. */
class DemoChronicleNumberTest {
    /** Without a number somebody typed, no session has moved and the count is 1, 2, 3. */
    @Test
    fun withoutTypedNumbersNoDemoSessionMoves() {
        val account = DemoAccount.snapshot()
        val roster = CharacterRoster(account.characters, account.sessions, emptyMap())
        assertTrue(roster.characters.isNotEmpty())
        for (record in roster.characters) {
            assertTrue(record.sessions.all { it.countedAfterNumber == null })
            val counted = record.sessions.reversed().mapNotNull { it.chronicleNumber }
            assertEquals((1..counted.size).toList(), counted)
        }
    }
}
