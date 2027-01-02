package io.github.scooper4711.chroniclekeeper.recordimport

import kotlin.test.Test
import kotlin.test.assertEquals

/** What the port does without the Apple app's patterns, at the edges. */
class PlainTextTest {
    @Test
    fun namesAreEqualWhateverTheCaseTheSpacesAndTheApostrophes() {
        assertEquals("wanderer's staff", PlainText.of("  Wanderer\u2019s\t\u00A0 STAFF \n"))
        assertEquals("", PlainText.of(" \t"))
    }

    @Test
    fun aKindInParenthesesStandsInFront() {
        assertEquals("minor healing potion", PlainText.ofItem("Healing Potion (Minor)"))
        assertEquals("minor healing potion", PlainText.ofItem("healing potion(MINOR) "))
        assertEquals("b wand (a)", PlainText.ofItem("Wand (A) (B)"))
    }

    @Test
    fun otherParenthesesStay() {
        for (name in listOf("(ghost) fetch", "(all of it)", "potion ()", "potion )", "a (b) c)")) {
            assertEquals(name, PlainText.ofItem(name))
        }
    }
}
