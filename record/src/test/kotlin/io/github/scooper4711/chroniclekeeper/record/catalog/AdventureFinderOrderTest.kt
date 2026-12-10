package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** This port's own tests of the order "Who can play…?" lists characters in, which the Swift tests don't pin. */
class AdventureFinderOrderTest {
    private val adventure = AdventureEntry.published(
        PublishedAdventure(Campaign.Pathfinder2, "#6-05: Sample Ashes", levelRange = LevelRange(1, 4))
    )

    @Test
    fun eligibleCharactersComeFirstThenThoseWhoPlayedItAndThoseOutsideTheLevels() {
        val roster = CharacterRoster(
            UnreportedFactory.characters,
            listOf(
                SessionFactory.session(title = "#6-05: Sample Ashes"),
                SessionFactory.session(
                    title = "#1-01: Another", characterName = "Sample Friend",
                    playerNumber = UnreportedFactory.FRIEND
                )
            )
        )
        val candidates = AdventureFinder.candidates(adventure, roster)
        assertEquals(listOf("Sample Friend", "Sample Hero"), candidates.map { it.character.name })
        assertEquals(listOf(UnreportedFactory.FRIEND, UnreportedFactory.HERO), candidates.map { it.id })
        assertTrue(candidates[0].eligibility.isEligible)
        assertTrue(!candidates[1].eligibility.isEligible)
    }

    @Test
    fun charactersWhoCanBothPlayGoByLevelThenByName() {
        val summaries = listOf(
            UnreportedFactory.summary("123456-2003", "Sample Zed"),
            UnreportedFactory.summary("123456-2004", "Sample Abe"),
            UnreportedFactory.summary("123456-2005", "Sample Mid")
        )
        // Three scenarios take Sample Mid to the second level.
        val sessions = (1..3).map {
            SessionFactory.session(
                title = "#1-0$it: Earlier", sessionNumber = it, characterName = "Sample Mid",
                playerNumber = "123456-2005"
            )
        }
        val candidates = AdventureFinder.candidates(adventure, CharacterRoster(summaries, sessions))
        assertEquals(listOf("Sample Abe", "Sample Zed", "Sample Mid"), candidates.map { it.character.name })
    }
}
