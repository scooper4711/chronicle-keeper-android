package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** What the Swift suites leave untested in the roster: its boons, its campaigns and the matcher's name rules. */
class CharacterRosterTest {
    private val hero = UnreportedFactory.summary()
    private val twin = UnreportedFactory.summary("123456-2003", name = "SAMPLE HERO")
    private val friend = UnreportedFactory.summary(UnreportedFactory.FRIEND, name = "Sample Friend")

    private fun boon(character: String, name: String): Boon = Boon(
        BoonFields(characterName = character, name = name, downloadURL = "https://example.com/boon?name=$name")
    )

    @Test
    fun attachingGivesEachBoonToTheCharacterItsNameNamesWhateverTheCase() {
        val roster = CharacterRoster(listOf(hero, friend), emptyList())
        val first = boon("sample hero", "First")
        val second = boon("Sample Hero", "Second")
        val third = boon("Sample Friend", "Third")
        val attached = roster.attaching(listOf(first, third, second))
        assertEquals(listOf(first, second), attached.boons(UnreportedFactory.HERO))
        assertEquals(listOf(third), attached.boons(UnreportedFactory.FRIEND))
        assertTrue(attached.unmatchedBoons.isEmpty())
        assertTrue(roster.boonsByCharacter.isEmpty())
        assertSame(roster.characters, attached.characters)
    }

    @Test
    fun aBoonWhoseNameNoCharacterOrTwoCharactersShareStaysUnmatched() {
        val roster = CharacterRoster(listOf(hero, twin, friend), emptyList())
        val shared = boon("Sample Hero", "Shared")
        val stranger = boon("Nobody", "Lost")
        val attached = roster.attaching(listOf(shared, stranger))
        assertEquals(listOf(shared, stranger), attached.unmatchedBoons)
        assertTrue(attached.boons(UnreportedFactory.HERO).isEmpty())
    }

    @Test
    fun attachingAgainStartsOverRatherThanAddingToWhatWasAttached() {
        val roster = CharacterRoster(listOf(hero), emptyList())
        val again = roster.attaching(listOf(boon("Sample Hero", "One"))).attaching(listOf(boon("Sample Hero", "Two")))
        assertEquals(listOf("Two"), again.boons(UnreportedFactory.HERO).map { it.name })
    }

    @Test
    fun charactersAreListedByCampaign() {
        val starfinder = UnreportedFactory.summary("123456-701", "Sample Pilot", Campaign.Starfinder1)
        val roster = CharacterRoster(listOf(starfinder, hero), emptyList())
        assertEquals(listOf(hero.number), roster.characters(Campaign.Pathfinder2).map { it.id })
        assertEquals(listOf(Campaign.Pathfinder2, Campaign.Starfinder1), roster.campaigns)
        assertEquals(Campaign.Starfinder1, roster.characters[0].campaign)
    }

    @Test
    fun aGameMasterSessionNeedsOneCharacterOfThatNameInItsCampaign() {
        val gameMaster = SessionFactory.session(playerNumber = "123456", characterName = "sample hero")
        val alone = CharacterRoster(listOf(hero, friend), listOf(gameMaster))
        assertEquals(1, alone.characters[0].sessions.size)
        val ambiguous = CharacterRoster(listOf(hero, twin), listOf(gameMaster))
        assertEquals(listOf(gameMaster), ambiguous.unmatchedSessions)
        val otherCampaign = UnreportedFactory.summary(campaign = Campaign.Starfinder2)
        val other = CharacterRoster(listOf(otherCampaign), listOf(gameMaster))
        assertEquals(listOf(gameMaster), other.unmatchedSessions)
    }

    @Test
    fun aPlayedSessionOfANumberNoSummaryHasIsUnmatchedWhateverItsName() {
        val stray = SessionFactory.session(playerNumber = "123456-9999")
        val roster = CharacterRoster(listOf(hero), listOf(stray))
        assertEquals(listOf(stray), roster.unmatchedSessions)
    }
}
