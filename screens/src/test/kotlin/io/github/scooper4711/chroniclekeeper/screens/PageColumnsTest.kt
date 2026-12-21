package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.screens.PageSection.Adventures
import io.github.scooper4711.chroniclekeeper.screens.PageSection.Boons
import io.github.scooper4711.chroniclekeeper.screens.PageSection.Header
import io.github.scooper4711.chroniclekeeper.screens.PageSection.Ledger
import io.github.scooper4711.chroniclekeeper.screens.PageSection.Reputation
import io.github.scooper4711.chroniclekeeper.screens.PageSection.Settings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which parts of a character's page go in which column (R12.10). */
class PageColumnsTest {
    private fun full(vararg sections: PageSection) = sections.map { PageBlock.Full(it) }

    @Test
    fun narrowStacksEveryPartInOrder() {
        assertEquals(
            full(Header, Reputation, Adventures, Ledger, Boons, Settings),
            PageColumns.of(hasReputation = true, hasLedger = true, isWide = false)
        )
    }

    @Test
    fun narrowLeavesOutWhatTheCampaignHasNot() {
        assertEquals(
            full(Header, Adventures, Boons, Settings),
            PageColumns.of(hasReputation = false, hasLedger = false, isWide = false)
        )
        assertEquals(
            full(Header, Reputation, Adventures, Boons, Settings),
            PageColumns.of(hasReputation = true, hasLedger = false, isWide = false)
        )
        assertEquals(
            full(Header, Adventures, Ledger, Boons, Settings),
            PageColumns.of(hasReputation = false, hasLedger = true, isWide = false)
        )
    }

    @Test
    fun wideTakesTheCompletePairsInTwoColumns() {
        assertEquals(
            listOf(PageBlock.Columns(listOf(Header, Adventures, Boons), listOf(Reputation, Ledger, Settings))),
            PageColumns.of(hasReputation = true, hasLedger = true, isWide = true)
        )
    }

    @Test
    fun wideWithoutReputationLetsTheHeaderSpanBothColumns() {
        assertEquals(
            listOf(
                PageBlock.Full(Header),
                PageBlock.Columns(listOf(Adventures, Boons), listOf(Ledger, Settings))
            ),
            PageColumns.of(hasReputation = false, hasLedger = true, isWide = true)
        )
    }

    @Test
    fun wideWithoutALedgerLetsTheAdventuresSpanBothColumnsBelowTheHeader() {
        assertEquals(
            listOf(
                PageBlock.Columns(listOf(Header), listOf(Reputation)),
                PageBlock.Full(Adventures),
                PageBlock.Columns(listOf(Boons), listOf(Settings))
            ),
            PageColumns.of(hasReputation = true, hasLedger = false, isWide = true)
        )
    }

    @Test
    fun wideWithNeitherSpansTheHeaderAndTheAdventures() {
        assertEquals(
            listOf(
                PageBlock.Full(Header),
                PageBlock.Full(Adventures),
                PageBlock.Columns(listOf(Boons), listOf(Settings))
            ),
            PageColumns.of(hasReputation = false, hasLedger = false, isWide = true)
        )
    }

    @Test
    fun theDetailPaneIsWideAtTheSwiftsMinimumAndNarrowerIsNot() {
        assertTrue(PageColumns.isWide(PageColumns.TWO_COLUMNS_WIDTH))
        assertFalse(PageColumns.isWide(PageColumns.TWO_COLUMNS_WIDTH - 1))
        assertEquals(840, PageColumns.TWO_COLUMNS_WIDTH)
    }

    @Test
    fun thePageStateAsksForTheColumnsItsCampaignNeeds() {
        val page = pageOf(hasReputation = false, hasLedger = false)
        assertEquals(PageColumns.of(false, false, true), page.blocks(isWide = true))
        assertEquals(PageColumns.of(false, false, false), page.blocks(isWide = false))
        assertEquals(PageColumns.of(true, true, true), pageOf(true, true).blocks(isWide = true))
    }

    @Test
    fun aCharacterWithoutBoonsStillPairsTheBoonsSectionWithTheSettings() {
        // The Swift's boons section always has its title, so it never leaves its partner to span (see `PageColumns`).
        val bare = pageOf(hasReputation = true, hasLedger = true)
        assertTrue(bare.boons.rows.isEmpty())
        assertEquals(PageColumns.of(true, true, true), bare.blocks(isWide = true))
    }

    private fun pageOf(hasReputation: Boolean, hasLedger: Boolean) = CharacterPageState(
        id = "123456-2001", name = "Sample Hero", initials = "SH", portraitFileName = "", subtitle = "",
        levelText = "", progress = 0.0, nextLevel = 2, unreported = null,
        reputation = if (hasReputation) ReputationState(emptyList(), false, null, "", "") else null,
        hasLedger = hasLedger,
        settings = SettingsFormState(listOf(1), 1, Track.Normal, ""),
        sheet = SheetState.Empty(""),
        adventures = AdventuresState("Adventures (0)", emptyList(), emptyList()),
        boons = BoonsState.None
    )
}
