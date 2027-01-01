package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.RewardPointType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The free lists' point types name a kind and a campaign. */
class RewardPointTypeTest {
    @Test
    fun freeListsAreRead() {
        val boons = assertNotNull(RewardPointType.parse("Chronicle Boons - PFS(2ed)"))
        assertEquals(RewardOffer.Kind.ChronicleBoon, boons.kind)
        assertEquals(Campaign.Pathfinder2, boons.campaign)
        val rewards = assertNotNull(RewardPointType.parse("Game Rewards - SFS"))
        assertEquals(RewardOffer.Kind.GameReward, rewards.kind)
        assertEquals(Campaign.Starfinder1, rewards.campaign)
    }

    /** Point types that are spent, or of an unknown campaign, are no free list. */
    @Test
    fun otherPointTypesAreLeftOut() {
        val texts = listOf("Achievement Points - PFS(2ed)", "Achievement Points - SFS2", "Playtest Points",
            "Game Rewards - PACS", "")
        for (text in texts) {
            assertNull(RewardPointType.parse(text), "\"$text\"")
        }
    }
}
