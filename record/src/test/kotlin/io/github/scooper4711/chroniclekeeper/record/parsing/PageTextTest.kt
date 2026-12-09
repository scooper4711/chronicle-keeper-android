package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.Fixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the port adds to the Swift's own tests: how a page's numbers and spaces are read. */
class PageTextTest {
    @Test
    fun decimalAcceptsOnlyDigitsASignAndAPoint() {
        val accepted = mapOf("6" to 6.0, "6.00" to 6.0, "6." to 6.0, ".5" to 0.5, "+5" to 5.0, "-5.25" to -5.25)
        for ((text, number) in accepted) {
            assertEquals(number, PageText.decimal(text), "\"$text\"")
        }
        val refused = listOf("NaN", "nan", "Infinity", "-Infinity", "inf", "1f", "1d", "1e3", "0x10", "1_0", " 5", "5 ",
            "", ".", "-.", "+", "1.2.3", "1,5", "\u0663", "\uFF15")
        for (text in refused) {
            assertNull(PageText.decimal(text), "\"$text\"")
        }
    }

    @Test
    fun integerAcceptsOnlyDigitsAndASign() {
        assertEquals(12, PageText.integer("12"))
        assertEquals(-3, PageText.integer("-3"))
        assertEquals(5, PageText.integer("+5"))
        for (text in listOf("", "1.5", "1e3", "0x1", "\u0663", " 5", "99999999999")) {
            assertNull(PageText.integer(text), "\"$text\"")
        }
    }

    @Test
    fun trimsSpacesAndTabsButNotLineBreaks() {
        assertEquals("GM 4\n", PageText.trimmedOfSpaces(" \t\u00A0GM 4\n\u202F"))
    }

    @Test
    fun aNonBreakingSpaceCountsAsSpaceInAPattern() {
        val html = "<p>51&nbsp;to&nbsp;77&nbsp;of&nbsp;77</p>"
        val page = SessionsPageParser.page(html)
        assertEquals(PageRange(first = 51, last = 77, total = 77), page.range)
    }

    @Test
    fun readsAnAccentedCharacterName() {
        val accented = "\u00C9lodie \u00C5ngstr\u00F6m"
        val html = Fixture.text("summary").replace("Tamsin Reedwater", accented)
        val character = SummaryPageParser.characters(html).first { it.number == "123456-2002" }
        assertEquals(accented, character.name)
        assertEquals(accented.length, character.name.length)
    }

    @Test
    fun aReputationThatIsNoPlainNumberIsNone() {
        for (text in listOf("NaN", "GM Infinity", "1e2", "\u2014", "")) {
            assertNull(ReputationText(text).value, "\"$text\"")
        }
        assertEquals(4.0, ReputationText("GM 4").value)
        assertEquals(true, ReputationText("GM 4").isGameMaster)
    }
}
