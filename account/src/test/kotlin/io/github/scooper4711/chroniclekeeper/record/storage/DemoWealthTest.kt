package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import kotlin.test.Test
import kotlin.test.assertEquals

/** The test of `DemoWealthTests` that needs a repository. */
class DemoWealthTest {
    @Test
    fun theRepositoryStartsWithTheSettingsItWasGiven() {
        val repository = InMemoryCharacterRepository(DemoWealth.settings)
        val expected = listOf("123456-2001", "123456-2002", "123456-2003", "123456-701")
        assertEquals(expected, repository.loadSettings().keys.sorted())
    }
}
