package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The test of `StoredCoverTests` that reads a saved account. */
class StoredCoverTest {
    @Test
    fun anAccountSavedBeforeCoversReadsAsHavingNone() {
        // An account saved before covers were looked up has no `covers` key: its default makes it read as none.
        val saved = """{"format": 1, "content": {"characters": [], "sessions": [],""" +
            """ "fetchedAt": "2026-11-01T10:00:00Z"}}"""
        val snapshot = SavedFileFormat.decode(AccountSnapshot.serializer(), saved.toByteArray())
        assertTrue(snapshot.covers.isEmpty())
        assertNull(snapshot.card)
        assertEquals(emptyList(), snapshot.boons)
    }
}
