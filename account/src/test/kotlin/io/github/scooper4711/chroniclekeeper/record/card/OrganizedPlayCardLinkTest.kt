package io.github.scooper4711.chroniclekeeper.record.card

import io.github.scooper4711.chroniclekeeper.record.parsing.SummaryPageParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The Summary tab's card button, read by `SummaryPageParser` (the Swift suite `OrganizedPlayCardLinkTests`). */
class OrganizedPlayCardLinkTest {
    private val base = "https://paizo.com"

    private fun link(text: String): OrganizedPlayCardLink? {
        val html = "<p><a href=\"/cgi-bin/WebObjects/Store.woa/wa/downloadOrgPlayCard?file=OrgPlayIDCard.pdf\" " +
            "class=\"button\">$text</a></p>"
        return SummaryPageParser.cardLink(html, base)
    }

    @Test
    fun readsTheCardsTitleFromTheButton() {
        val card = assertNotNull(link("Download Your\n  Organized Play\n  Card"))
        assertEquals("Organized Play", card.title)
        assertEquals(
            "https://paizo.com/cgi-bin/WebObjects/Store.woa/wa/downloadOrgPlayCard?file=OrgPlayIDCard.pdf",
            card.downloadURL
        )
    }

    @Test
    fun aButtonWordedOtherwiseIsStillTheCard() {
        assertEquals("Organized Play", link("Your ID")?.title)
    }

    @Test
    fun aPageWithoutTheButtonHasNoCard() {
        assertNull(SummaryPageParser.cardLink("<p>Nothing here</p>", base))
    }
}
