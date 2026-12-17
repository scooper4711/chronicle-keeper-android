package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SummaryPageParserTest {
    @Test
    fun readsEveryCharacter() {
        val characters = SummaryPageParser.characters(Fixture.text("summary"))
        assertEquals(9, characters.size)
        assertEquals(5, characters.map { it.campaign }.count { it == Campaign.Pathfinder2 })
    }

    @Test
    fun readsFactionsAndFame() {
        val characters = SummaryPageParser.characters(Fixture.text("summary"))
        val character = assertNotNull(characters.firstOrNull { it.number == "123456-2002" })
        assertEquals(Campaign.Pathfinder2, character.campaign)
        assertEquals(
            listOf("Envoy's Alliance", "Horizon Hunters", "Verdant Wheel", "Vigilant Seal"),
            character.factions.map { it.name }
        )
        assertEquals(68, character.factions[1].value)
        assertEquals(listOf(NamedValue(name = "Fame", value = 89)), character.standing)
    }

    @Test
    fun readsFameWithAThousandsComma() {
        val html = Fixture.text("summary").replace("Fame: 89", "Fame: 1,089")
        val character = assertNotNull(SummaryPageParser.characters(html).firstOrNull { it.number == "123456-2002" })
        assertEquals(listOf(NamedValue(name = "Fame", value = 1089)), character.standing)
    }

    @Test
    fun readsANegativeValue() {
        val html = Fixture.text("summary").replace("Fame: 89", "Fame: -3")
        val character = assertNotNull(SummaryPageParser.characters(html).firstOrNull { it.number == "123456-2002" })
        assertEquals(listOf(NamedValue(name = "Fame", value = -3)), character.standing)
    }

    @Test
    fun readsStarfinderFirstEditionTotalReputation() {
        val characters = SummaryPageParser.characters(Fixture.text("summary"))
        val character = assertNotNull(characters.firstOrNull { it.campaign == Campaign.Starfinder1 })
        assertEquals(listOf("Total Reputation"), character.standing.map { it.name })
    }

    @Test
    fun leavesStarfinderSecondEditionWithoutStanding() {
        val characters = SummaryPageParser.characters(Fixture.text("summary"))
        val starfinder = characters.filter { it.campaign == Campaign.Starfinder2 }
        assertEquals(3, starfinder.size)
        assertTrue(starfinder.all { it.factions.isEmpty() && it.standing.isEmpty() })
    }

    @Test
    fun ignoresPagesWithoutCharacters() {
        assertTrue(SummaryPageParser.characters("<html><body><p>Sign in</p></body></html>").isEmpty())
    }
}
