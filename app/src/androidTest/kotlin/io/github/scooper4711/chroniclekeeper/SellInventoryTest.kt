package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.screens.SaleRow
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.SELL_CHOSEN
import io.github.scooper4711.chroniclekeeper.ui.ledgerSellTag
import io.github.scooper4711.chroniclekeeper.ui.sellItemTag
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sell Inventory on the demo account (Valeria), as the Swift's `testSellInventorySellsWhatsTickedAfterTheAdventure`:
 * what was bought earlier and is still owned is listed, and what's ticked sells in one go after that adventure
 * (R5.15). The demo's store is made afresh at each start, so nothing is undone.
 */
@RunWith(AndroidJUnit4::class)
class SellInventoryTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val valeria = "123456-2001"
    private val longsword = "demo-longsword"
    private val armor = "demo-leatherarmor"
    private val after = "9002#2"

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    /** Proves the whole row ticks, the button counts and totals, and the sale lands after the adventure. */
    @Test
    fun whatIsTickedSellsAfterTheAdventure() {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        AppLaunch.app.appScreen.browser.select(valeria)
        compose.waitForTag(CHARACTER_HEADING)
        compose.onNodeWithTag(ledgerSellTag(after)).performScrollTo().performClick()
        compose.waitForTag(sellItemTag(longsword))
        // Leather armor is sold already, so it isn't offered again.
        compose.waitForNoTag(sellItemTag(armor))
        compose.onNodeWithTag(SELL_CHOSEN).assertIsNotEnabled()
        compose.onNodeWithTag(sellItemTag(longsword)).performClick()
        compose.onNodeWithTag(SELL_CHOSEN).assertIsEnabled().assertTextContains("Sell 1 \u00b7 +0.5 gp")
        compose.onNodeWithTag(SELL_CHOSEN).performClick()
        compose.waitForNoTag(SELL_CHOSEN)
        compose.waitUntil(TIMEOUT_MILLIS) { saleIds().contains(longsword) }
    }

    private fun saleIds(): List<String> =
        AppLaunch.app.appScreen.browser.characterPage.page.value?.ledger?.groups
            ?.firstOrNull { it.id == after }?.rows.orEmpty().filterIsInstance<SaleRow>().map { it.purchaseId }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
