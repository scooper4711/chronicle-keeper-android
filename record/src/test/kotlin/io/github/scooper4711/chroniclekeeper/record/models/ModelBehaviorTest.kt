package io.github.scooper4711.chroniclekeeper.record.models

import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.ModelSamples.moment
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelBehaviorTest {
    private fun boon(link: String, uses: Int? = null) = Boon(
        BoonFields(characterName = "Sample Hero", name = "Sample Boon", remainingUses = uses, downloadURL = link)
    )

    @Test
    fun `a boon is identified by the keys in its link`() {
        val boon = boon("https://example.com/boon.pdf?character=17&reward=a%20b&other=1")
        assertEquals("17/a b", boon.id)
    }

    @Test
    fun `a boon's keys are read from a link a strict reader refuses`() {
        assertEquals("17/2", boon("https://example.com/a boon.pdf?character=17&reward=2").id)
        assertEquals("17/a|b", boon("https://example.com/boon.pdf?character=17&reward=a|b#top").id)
        assertEquals("1+1/a b", boon("https://example.com/boon.pdf?character=1+1&reward=a%20b").id)
        assertEquals("1+1/2", boon("https://example.com/boon.pdf?character=1%2B1&reward=2").id)
    }

    @Test
    fun `a boon falls back to its names when the link lacks a key`() {
        assertEquals("Sample Hero/Sample Boon", boon("https://example.com/boon.pdf?character=17").id)
        assertEquals("Sample Hero/Sample Boon", boon("https://example.com/boon.pdf?character&reward=2").id)
        assertEquals("Sample Hero/Sample Boon", boon("https://example.com/boon.pdf").id)
        assertEquals("Sample Hero/Sample Boon", boon("https://example.com/boon.pdf#x?character=1&reward=2").id)
    }

    @Test
    fun `a broken escape costs a boon's link none of its keys`() {
        val named = boon("https://example.com/boon?character=17&reward=4&file=50% Off_1-1.pdf")
        assertEquals("17/4", named.id)
        assertEquals("%zz/2", boon("https://example.com/?character=%zz&reward=2").id)
        assertEquals("17/100%", boon("https://example.com/?character=17&reward=100%").id)
    }

    @Test
    fun `a boon made from its fields keeps them`() {
        val boon = boon("https://example.com/boon.pdf", uses = 2)
        assertEquals(2, boon.remainingUses)
        assertEquals(1, boon.quantity)
        assertEquals("file:///", Boon(BoonFields()).downloadURL)
    }

    @Test
    fun `a level range knows its levels`() {
        val range = LevelRange(lowest = 3, highest = 7)
        assertTrue(range.contains(3) && range.contains(7) && !range.contains(8))
        assertEquals("Designed for levels 3\u20137", range.summaryText)
        assertEquals("Designed for level 5", LevelRange(lowest = 5, highest = 5).summaryText)
    }

    @Test
    fun `a session knows its campaign and character`() {
        val played = ModelSamples.session()
        assertEquals(Campaign.Pathfinder2, played.campaign)
        assertEquals("123456-2001", played.characterNumber)
        assertTrue(played.isReported)
        val unreported = ModelSamples.session(fields = PlayedSessionFields(playerNumber = "", unreportedID = "x1"))
        assertFalse(unreported.isReported)
    }

    @Test
    fun `a session is filed under its event, its number and the character's name`() {
        val played = ModelSamples.session()
        assertEquals("1234#7#Sample Hero", played.id)
        assertEquals("1234#7", played.keyWithinCharacter)
    }

    @Test
    fun `a session made from a sheet is filed under the sheet's key`() {
        val unreported = ModelSamples.session(fields = PlayedSessionFields(unreportedID = "x1"))
        assertEquals("unreported/x1", unreported.id)
        assertEquals("unreported/x1", unreported.keyWithinCharacter)
    }

    @Test
    fun `a session of a game master names no character`() {
        val gameMaster = PlayedSession(PlayedSessionFields(playerNumber = "123456", isGameMaster = true))
        assertNull(gameMaster.characterNumber)
    }

    @Test
    fun `reward point types are the two free kinds of a known campaign`() {
        val chronicle = RewardPointType.parse("Chronicle Boons - PFS(2ed)")
        assertEquals(RewardPointType(RewardOffer.Kind.ChronicleBoon, Campaign.Pathfinder2), chronicle)
        assertEquals(RewardOffer.Kind.GameReward, RewardPointType.parse(" Game Rewards -  SFS ")?.kind)
        assertNull(RewardPointType.parse("Achievement Points - PFS(2ed)"))
        assertNull(RewardPointType.parse("Game Rewards - XYZ"))
        assertNull(RewardPointType.parse("Game Rewards"))
    }

    @Test
    fun `a reward offer has a stable identity`() {
        assertEquals("PFS2|chronicleBoon|Sample Boon", ModelSamples.reward.id)
        val type = RewardPointType(RewardOffer.Kind.GameReward, Campaign.Starfinder1)
        assertEquals("SFS1|gameReward|Fame", RewardOffer(type, "Fame", "Free.").id)
    }

    @Test
    fun `reward lists go stale after 30 days, or after a day when empty`() {
        val full = RewardCatalog(listOf(ModelSamples.reward), moment)
        val empty = RewardCatalog(emptyList(), moment)
        assertFalse(full.isStale(moment.plus(Duration.ofDays(30))))
        assertTrue(full.isStale(moment.plus(Duration.ofDays(30)).plusSeconds(1)))
        assertFalse(empty.isStale(moment.plus(Duration.ofDays(1))))
        assertTrue(empty.isStale(moment.plus(Duration.ofDays(1)).plusSeconds(1)))
    }

    @Test
    fun `a character summary is identified by its number`() {
        val summary = CharacterSummary("123456-2001", Campaign.Pathfinder2, "A. Player", emptyList(), emptyList())
        assertEquals("123456-2001", summary.id)
    }
}
