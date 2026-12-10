package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import kotlin.test.Test
import kotlin.test.assertTrue

/** The test of `BoonDownloadTests` that reads a saved account. */
class BoonDownloadTest {
    @Test
    fun aSnapshotSavedBeforeBoonsHasNone() {
        // An account saved before boons were read has no `boons` key: its default makes it read as none.
        val saved = """{"format": 1, "content": {"characters": [], "sessions": [],""" +
            """ "fetchedAt": "2026-11-18T10:00:00Z"}}"""
        assertTrue(SavedFileFormat.decode(AccountSnapshot.serializer(), saved.toByteArray()).boons.isEmpty())
    }
}
