package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The demo's folds, kept in memory per character and group. */
class MemoryLedgerFoldsTest {
    @Test
    fun aFoldIsKeptPerCharacterAndGroupUntilItIsOpenedAgain() {
        val folds = MemoryLedgerFolds()
        assertFalse(folds.isFolded("123456-2001", "9001#1"))
        folds.setFolded("123456-2001", "9001#1", isFolded = true)
        assertTrue(folds.isFolded("123456-2001", "9001#1"))
        assertFalse(folds.isFolded("123456-2001", "start"))
        assertFalse(folds.isFolded("123456-2002", "9001#1"))
        folds.setFolded("123456-2001", "9001#1", isFolded = false)
        assertFalse(folds.isFolded("123456-2001", "9001#1"))
    }
}
