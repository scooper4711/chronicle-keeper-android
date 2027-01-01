package io.github.scooper4711.chroniclekeeper.adventures

import kotlin.test.Test
import kotlin.test.assertEquals

class AdventureTitleOrderTest {
    @Test
    fun aCampaignsCodeBeforeTheNumberIsLeftOut() {
        val codes = listOf("PFS", "PFS1", "PFS2", "PFS(1ed)", "PFS(2ed)", "SFS", "SFS1", "SFS2", "SFS(1ed)", "SFS(2ed)")
        for (code in codes) {
            assertEquals("#1-15: Sample Ruins", AdventureTitleOrder.withoutCampaign("$code #1-15: Sample Ruins"), code)
        }
    }

    @Test
    fun otherWordsBeforeTheNumberStay() {
        for (title in listOf("Special #6-00: Sample", "Pathfinder Bounty #9: Sample", "SFS2 Special #1-00: Sample")) {
            assertEquals(title, AdventureTitleOrder.withoutCampaign(title))
        }
    }

    @Test
    fun aTitleWithoutACodeOrANumberStays() {
        for (title in listOf("#1-03: Sample", "A Homemade Adventure", "SFS2", "")) {
            assertEquals(title, AdventureTitleOrder.withoutCampaign(title))
        }
    }
}
