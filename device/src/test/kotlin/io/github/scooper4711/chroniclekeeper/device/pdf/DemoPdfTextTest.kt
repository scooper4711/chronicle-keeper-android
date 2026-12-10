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

    private val page = "Chronicle Sheet\n\nSample Scenario\n\nDemo chronicle: not a real Organized Play document."

    @Test
    fun theNoteIsTheLastLine() {
        assertEquals("Demo chronicle: not a real Organized Play document.", DemoPdfText.note(page))
    }

    @Test
    fun aTextOfOneLineIsAllNote() {
        assertEquals("Only a line", DemoPdfText.note("Only a line"))
        assertEquals("", DemoPdfText.aboveNote("Only a line"))
    }

    @Test
    fun theTextAboveTheNoteAndTheNoteMakeTheWholeText() {
        assertEquals(page, DemoPdfText.aboveNote(page) + DemoPdfText.note(page))
        assertEquals("Chronicle Sheet\n\nSample Scenario\n\n", DemoPdfText.aboveNote(page))
    }

    @Test
    fun anOverflowKeepsTheNoteAtTheBottomOfTheSpace() {
        assertEquals(600f, DemoPdfText.noteTop(24f, 624f))
    }

    @Test
    fun aNoteTallerThanTheSpaceStartsAtTheTop() {
        assertEquals(0f, DemoPdfText.noteTop(700f, 648f))
    }
}
