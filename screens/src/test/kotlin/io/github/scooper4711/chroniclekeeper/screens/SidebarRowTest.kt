package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The detail finds the selected character's row in the sidebar, whichever campaign it is under. */
class SidebarRowTest {
    private val hero = row("123456-2001", "Sample Hero", Campaign.Pathfinder2)
    private val friend = row("123456-701", "Sample Friend", Campaign.Starfinder2)
    private val sidebar = SidebarState(
        sections = listOf(
            CampaignSection(Campaign.Pathfinder2, Campaign.Pathfinder2.displayName, listOf(hero)),
            CampaignSection(Campaign.Starfinder2, Campaign.Starfinder2.displayName, listOf(friend))
        )
    )

    @Test
    fun findsARowInAnySection() {
        assertEquals(hero, sidebar.row("123456-2001"))
        assertEquals(friend, sidebar.row("123456-701"))
    }

    @Test
    fun findsNoRowForANumberNoSectionHas() {
        assertNull(sidebar.row("123456-2009"))
        assertNull(SidebarState().row("123456-2001"))
    }

    private fun row(id: String, name: String, campaign: Campaign) = CharacterRowState(
        id = id, name = name, initials = BrowserText.initials(name), campaign = campaign, portraitFileName = "",
        levelText = "Lv 1 \u00B7 0/12 XP", progress = 0.0, nextLevel = 2, claimable = null, unreported = null
    )
}
