package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import kotlin.test.Test
import kotlin.test.assertEquals

/** The test of `DemoWealthTests` that needs a repository. */
class DemoWealthTest {
    @Test
    fun theRepositoryStartsWithTheSettingsItWasGiven() {
        val repository = InMemoryCharacterRepository(DemoWealth.settings)
        assertEquals(listOf("123456-2001", "123456-2002", "123456-701"), repository.loadSettings().keys.sorted())
    }
}
