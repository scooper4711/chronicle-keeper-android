package io.github.scooper4711.chroniclekeeper.device.pdf

import kotlin.test.Test
import kotlin.test.assertEquals

/** The words on a demo boon's page, as the Swift's `DemoBoons.pdf(title:text:)` puts them together. */
class DemoPdfTextTest {
    @Test
    fun aBoonPageHasTheNameTheDescriptionAndTheDemoNote() {
        assertEquals(
            "Sample Boon\n\nA made-up boon.\n\nDemo boon: not a real Organized Play document.",
            DemoPdfText.boon("Sample Boon", "A made-up boon.")
        )
    }
}
