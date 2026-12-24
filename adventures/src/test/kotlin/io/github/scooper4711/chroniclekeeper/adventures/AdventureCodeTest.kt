package io.github.scooper4711.chroniclekeeper.adventures

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AdventureCodeTest {
    /** The title lines of chronicle sheets, as the seasons print them and as text recognition may give them. */
    @Test
    fun codeFromASheetsTitle() {
        val cases = listOf(
            "Pathfinder Society Scenario #1\u201300:" to "1-00",
            "Scenario #2-13:" to "2-13",
            "Scenario # 6-04" to "6-04",
            "Scenario #1\u201404" to "1-04",
            "Pathfinder Society 8-01: Intro to the Sample Year" to "8-01",
            "Quest #22" to "Quest 22",
            "Bounty #19:" to "Bounty 19",
        )
        for ((text, code) in cases) {
            assertEquals(code, AdventureCode.inText(text), text)
        }
    }

    @Test
    fun textWithoutACode() {
        val texts = listOf(
            "Pathfinder Society Intro: Year of Sample Influence", "Intro #1:", "Character Chronicle #", ""
        )
        for (text in texts) {
            assertNull(AdventureCode.inText(text), "\"$text\"")
        }
    }

    /** A scenario number as the user types it for a sheet added ahead of its report (R1.14). */
    @Test
    fun codeAsTyped() {
        val cases = listOf(
            "6-04" to "6-04", "#6-4" to "6-04", " 6 \u2013 04 " to "6-04", "1-00" to "1-00",
            "quest 14" to "Quest 14", "Quest #14" to "Quest 14", "BOUNTY19" to "Bounty 19",
            "Pathfinder Society Scenario #2-13:" to "2-13",
        )
        for ((text, code) in cases) {
            assertEquals(code, AdventureCode.typed(text), "\"$text\"")
        }
    }

    @Test
    fun typedTextThatIsNoScenarioNumber() {
        for (text in listOf("", "six", "6", "6-04b", "Quest", "Module 3")) {
            assertNull(AdventureCode.typed(text), "\"$text\"")
        }
    }

    @Test
    fun aCodeOfNoKnownShapeIsItsOwnTitle() {
        assertEquals("Special", AdventureCode.title("Special"))
    }

    @Test
    fun aTitleFromACodeCarriesTheCode() {
        val cases = mapOf("6-04" to "#6-04", "Quest 14" to "Quest #14", "Bounty 19" to "Bounty #19")
        for ((code, title) in cases) {
            assertEquals(title, AdventureCode.title(code))
            assertEquals(code, AdventureCode.inText(title))
        }
    }
}
