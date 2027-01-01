package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory.HERO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Covering a repeat with a Replay, and taking it off, from the session's details. */
class ReplayStoreTest {
    @Test
    fun useAndRemoveAReplay() = storeTest { scope ->
        val title = "#6-08: Sample Scenario 8"
        val account = AccountBox(
            listOf(
                DuplicateFactory.session(title, day = 1),
                DuplicateFactory.session(title, day = 2, isGameMaster = true)
            )
        )
        val store = scope.store { account.value }
        store.refresh()
        val repeated = assertNotNull(record(HERO, store).sessions.firstOrNull { !it.counts })
        store.useReplay(repeated.session, HERO)
        assertTrue(record(HERO, store).sessions.all { it.counts })
        store.removeReplay(repeated.session, HERO)
        assertEquals(1, record(HERO, store).sessions.count { !it.counts })
    }
}
