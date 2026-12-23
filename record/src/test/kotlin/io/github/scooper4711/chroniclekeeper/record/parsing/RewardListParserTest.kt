package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RewardListParserTest {
    /** The Boons tab links to the four free lists, and the lists that cost points are left out. */
    @Test
    fun findsTheFreeLists() {
        val links = RewardListParser.links(Fixture.text("boons"))
        val titles = listOf(
            "Chronicle Boons - PFS(2ed)", "Game Rewards - PFS(2ed)", "Chronicle Boons - SFS", "Game Rewards - SFS"
        )
        val campaigns = listOf(Campaign.Pathfinder2, Campaign.Pathfinder2, Campaign.Starfinder1, Campaign.Starfinder1)
        assertEquals(titles, links.map { it.title })
        assertEquals(campaigns, links.map { it.type.campaign })
        assertEquals("_2", links[1].link.containerID)
        assertEquals("/cgi-bin/WebObjects/Store.woa/1/ajax/SESSIONTEST/0.Rewards.2.9.0.1.1", links[1].link.path)
    }

    /** A page without lists has no links. */
    @Test
    fun aPageWithoutListsHasNone() {
        assertTrue(RewardListParser.links("<html><body><p>Boons you have purchased:</p></body></html>").isEmpty())
    }

    /** A list's link without an Ajax target means the page changed. */
    @Test
    fun aLinkWithoutATargetIsAnError() {
        val html = """<a href="/somewhere">Rewards purchaseable with Game Rewards - SFS (click to expand)</a>"""
        assertFailsWith<ParsingError> { RewardListParser.links(html) }
    }

    /** An opened list gives each row's name and description, with its kind and campaign. */
    @Test
    fun readsAnOpenedList() {
        val offers = RewardListParser.offers(
            Fixture.text("reward-list-chronicle-pfs2-ajax"), list = "Chronicle Boons - PFS(2ed)"
        )
        assertEquals(8, offers.size)
        assertTrue(offers.all { it.kind == RewardOffer.Kind.ChronicleBoon && it.campaign == Campaign.Pathfinder2 })
        assertEquals("PFS (2ed) Scenario #1\u201304: Bandits of Immenwood Boon A", offers[0].name)
        assertEquals("PFS (2ed) Scenario #4-03: Stalwart Shield", offers[4].name)
        val summary = "Gain access to an intelligent shield. Must have played Linnorm's Legacy to download."
        assertEquals(summary, offers[4].summary)
        assertEquals(8, offers.map { it.id }.toSet().size)
    }

    /** Game Rewards and the Starfinder lists read the same way. */
    @Test
    fun readsTheOtherLists() {
        val game = RewardListParser.offers(Fixture.text("reward-list-game-pfs2-ajax"), list = "Game Rewards")
        assertTrue("Master Hireling" in game.map { it.name })
        assertTrue(game.all { it.kind == RewardOffer.Kind.GameReward && it.campaign == Campaign.Pathfinder2 })
        val starfinder = RewardListParser.offers(Fixture.text("reward-list-game-sfs-ajax"), list = "Game Rewards - SFS")
        assertEquals(2, starfinder.size)
        assertTrue(starfinder.all { it.campaign == Campaign.Starfinder1 })
    }

    /** Rows that cost points, or of another point type, are left out. */
    @Test
    fun leavesOutWhatIsNotFree() {
        val html = """
            <table><tr><th>Name</th><th>Description</th><th>Price</th><th>Point Type</th><th>Character</th></tr>
            <tr><td>Free</td><td>Is free.</td><td><div>0</div></td><td>Game Rewards - PFS(2ed)</td><td></td></tr>
            <tr><td>Costly</td><td>Costs.</td><td><div>4</div></td><td>Game Rewards - PFS(2ed)</td><td></td></tr>
            <tr><td>Spent</td><td>Spent.</td><td><div>0</div></td><td>Achievement Points - PFS(2ed)</td><td></td></tr>
            <tr><td></td><td>Nameless.</td><td><div>0</div></td><td>Game Rewards - PFS(2ed)</td><td></td></tr>
            </table>
        """.trimIndent()
        assertEquals(listOf("Free"), RewardListParser.offers(html, list = "Game Rewards").map { it.name })
    }

    /** The reward table is found inside the page's layout table. */
    @Test
    fun findsTheTableInsideALayoutTable() {
        val inner = Fixture.text("reward-list-game-sfs-ajax")
        val html = "<table><tr><td>Menu</td><td>$inner</td></tr></table>"
        assertEquals(2, RewardListParser.offers(html, list = "Game Rewards - SFS").size)
    }

    /** An answer without the table means the page changed, and says which list. */
    @Test
    fun anAnswerWithoutATableIsAnError() {
        val error = assertFailsWith<ParsingError> {
            RewardListParser.offers("<p>Please sign in.</p>", list = "Game Rewards - SFS")
        }
        assertEquals("Reading the list of Game Rewards - SFS", error.operation)
        assertEquals("the list has no table of rewards", error.reason)
    }

    @Test
    fun aPriceThatIsNoPlainNumberIsNotFree() {
        for (price in listOf("NaN", "0f", "0e0", "Infinity", "")) {
            assertTrue(RewardListParser.offers(rewardTable(price), list = "Game Rewards").isEmpty(), "\"$price\"")
        }
        val prices = listOf("0", "0.00", "-0", "+0", ".0", "0.")
        for (price in prices) {
            assertEquals(1, RewardListParser.offers(rewardTable(price), list = "Game Rewards").size, "\"$price\"")
        }
    }

    @Test
    fun aLinksTextLeavesOutItsSessionBoundPath() {
        val links = RewardListParser.links(Fixture.text("boons"))
        val page = SessionsPage(sessions = emptyList(), range = null, nextPage = links.first().link, cardGameRows = 0)
        for (text in listOf(links.first().link.toString(), links.first().toString(), page.toString())) {
            assertTrue("/" !in text && links.first().link.containerID in text, text)
        }
    }

    private fun rewardTable(price: String): String = """
        <table><tr><th>Name</th><th>Description</th><th>Price</th><th>Point Type</th></tr>
        <tr><td>Sample Reward</td><td>Is sample.</td><td>$price</td><td>Game Rewards - PFS(2ed)</td></tr>
        </table>
    """.trimIndent()
}
