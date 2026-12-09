package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.parsing.BoonsPageParser
import io.github.scooper4711.chroniclekeeper.record.parsing.SummaryPageParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoonRosterTest {
    @Test
    fun boonsGoToTheCharacterTheyName() {
        val summaries = SummaryPageParser.characters(Fixture.text("summary"))
        val named = BoonsPageParser.boons(Fixture.text("boons"), "https://paizo.com").map { boon ->
            val character = if (boon.characterName == "Someone Else") "Nobody" else summaries[0].name
            Boon(BoonFields(characterName = character, name = boon.name, downloadURL = boon.downloadURL))
        }
        val roster = CharacterRoster(summaries, emptyList()).attaching(named)
        assertEquals(4, roster.boons(summaries[0].number).size)
        assertEquals(listOf("Nobody"), roster.unmatchedBoons.map { it.characterName })
        assertTrue(roster.boons(summaries[1].number).isEmpty())
    }
}
