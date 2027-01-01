package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Points column's readings that the Swift's own tests reach only through whole pages. */
class PointsParserTest {
    @Test
    fun addsAchievementPointsAndTakesTheirCampaign() {
        val points = PointsParser.points("6.00 Achievement Points - PFS(2ed)<br>\n2.5 Achievement Points - PFS(2ed)")
        assertEquals(8.5, points.achievementPoints)
        assertEquals(Campaign.Pathfinder2, points.campaign)
    }

    @Test
    fun aGameMasterCreditNamesTheCampaignWhenNoPointsDo() {
        val cases = mapOf(
            "1.00 Pathfinder Society (second edition) GM Credits" to Campaign.Pathfinder2,
            "0.25 Pathfinder Society GM Credits" to Campaign.Pathfinder1,
            "1.00 Starfinder Society (second edition) GM Credits" to Campaign.Starfinder2,
            "1.00 Starfinder Society GM Credits" to Campaign.Starfinder1,
        )
        for ((line, campaign) in cases) {
            val points = PointsParser.points(line)
            assertEquals(campaign, points.campaign, line)
            assertEquals(line.substringBefore(" ").toDouble(), points.gmCredits, line)
        }
    }

    @Test
    fun achievementPointsKeepTheirCampaignWhateverTheCreditsSay() {
        val html = "1.00 Starfinder Society GM Credits<br />6.00 Achievement Points - PFS(2ed)<BR>"
        val points = PointsParser.points(html)
        assertEquals(Campaign.Pathfinder2, points.campaign)
        assertEquals(1.0, points.gmCredits)
    }

    @Test
    fun aNumberThatIsNoNumberCountsForNothing() {
        val points = PointsParser.points("1.2.3 Achievement Points - SFS2<br>. Achievement Points - SFS2")
        assertEquals(0.0, points.achievementPoints)
        assertEquals(Campaign.Starfinder2, points.campaign)
    }
}
