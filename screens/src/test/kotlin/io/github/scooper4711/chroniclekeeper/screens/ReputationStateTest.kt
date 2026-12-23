package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import kotlin.test.Test
import kotlin.test.assertEquals

/** The folded Reputation section's line (`ReputationGrid`'s `folded`), which the state decides and the app draws. */
class ReputationStateTest {
    @Test
    fun theFoldedLineAbbreviatesTheFactionsAndSpeaksTheirFullNames() {
        val character = CharacterSummary(
            "123456-2001", Campaign.Pathfinder2, "A. Player",
            factions = listOf(NamedValue("Envoy's Alliance", 12), NamedValue("Grand Archive", 4)),
            standing = listOf(NamedValue("Fame", 56))
        )
        val reputation = ReputationState.of(character, CampaignRules(Campaign.Pathfinder2))
        assertEquals("EA 12 · GA 4 · Fame 56", reputation.folded)
        assertEquals("Envoy's Alliance 12, Grand Archive 4, Fame 56", reputation.foldedDescription)
    }

    @Test
    fun aCharacterWithNoReputationFoldsToTheNoteNotAnEmptyLine() {
        val none = CharacterSummary("123456-2001", Campaign.Pathfinder2, "A. Player", emptyList(), emptyList())
        val reputation = ReputationState.of(none, CampaignRules(Campaign.Pathfinder2))
        assertEquals(ReputationState.EMPTY_NOTE, reputation.folded)
        assertEquals(ReputationState.EMPTY_NOTE, reputation.foldedDescription)
    }
}
