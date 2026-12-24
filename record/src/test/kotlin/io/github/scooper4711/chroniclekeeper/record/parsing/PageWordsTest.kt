package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.Fixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the port adds to the Swift's own tests: how the parsers read a page's numbers and spaces with `PageText`. */
class PageWordsTest {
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
