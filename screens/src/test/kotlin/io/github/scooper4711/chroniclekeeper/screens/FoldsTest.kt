package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The sections' keys, which must stay the Swift's, and the demo's folds, kept in memory. The ledger's key is pinned in
 * `LedgerColumnsTest`.
 */
class FoldsTest {
    @Test
    fun aFoldIsKeptByItsKeyUntilItIsOpenedAgain() {
        val folds = MemoryFolds()
        val group = Folds.ledgerKey("123456-2001", "9001#1")
        assertFalse(folds.isFolded(group))
        folds.setFolded(group, isFolded = true)
        assertTrue(folds.isFolded(group))
        assertFalse(folds.isFolded(Folds.ledgerKey("123456-2001", "start")))
        assertFalse(folds.isFolded(Folds.ledgerKey("123456-2002", "9001#1")))
        assertFalse(folds.isFolded(Folds.sectionKey("boons")))
        folds.setFolded(group, isFolded = false)
        assertFalse(folds.isFolded(group))
    }

    /** `CollapsibleSection.swift:21` and `ReputationGrid.swift:12`, with the Swift's section ids. */
    @Test
    fun theSectionsKeysAreTheSwifts() {
        val keys = listOf("adventures", "boons", "notes", "wealth", "reputation").map(Folds::sectionKey)
        assertEquals(
            listOf(
                "section.adventures.collapsed", "section.boons.collapsed", "section.notes.collapsed",
                "section.wealth.collapsed", "section.reputation.collapsed"
            ),
            keys
        )
    }
}
