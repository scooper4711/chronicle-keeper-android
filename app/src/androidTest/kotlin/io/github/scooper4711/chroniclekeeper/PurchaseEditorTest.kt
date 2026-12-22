package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.screens.LedgerEditing
import io.github.scooper4711.chroniclekeeper.screens.LedgerState
import io.github.scooper4711.chroniclekeeper.screens.LedgerText
import io.github.scooper4711.chroniclekeeper.screens.OpeningRow
import io.github.scooper4711.chroniclekeeper.screens.PurchaseRow
import io.github.scooper4711.chroniclekeeper.screens.PurchaseText
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.LINK_PICKER
import io.github.scooper4711.chroniclekeeper.ui.PURCHASE_EDITOR
import io.github.scooper4711.chroniclekeeper.ui.PURCHASE_FINISH
import io.github.scooper4711.chroniclekeeper.ui.PURCHASE_NAME
import io.github.scooper4711.chroniclekeeper.ui.PURCHASE_PRICE
import io.github.scooper4711.chroniclekeeper.ui.QUANTITY_UP
import io.github.scooper4711.chroniclekeeper.ui.ledgerAddTag
import io.github.scooper4711.chroniclekeeper.ui.ledgerChoiceTag
import io.github.scooper4711.chroniclekeeper.ui.ledgerMenuTag
import io.github.scooper4711.chroniclekeeper.ui.ledgerRowTag
import io.github.scooper4711.chroniclekeeper.ui.moneyFieldTag
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The purchase editor and the money field on the demo account (Valeria): adding a custom item, editing a purchase's
 * quantity, typing an adventure's gold, and linking Zix-7's drone to his boon. The demo's store is made afresh at
 * each start, so nothing is undone.
 */
@RunWith(AndroidJUnit4::class)
class PurchaseEditorTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val valeria = "123456-2001"
    private val longsword = "demo-longsword"
    private val zix = "123456-701"
    private val drone = "demo-holoskindrone"
    private val screen
        get() = AppLaunch.app.appScreen.browser.characterPage

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun open() {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        AppLaunch.app.appScreen.browser.select(valeria)
        compose.waitForTag(CHARACTER_HEADING)
    }

    private fun ledger(): LedgerState? = screen.page.value?.ledger

    private fun purchases(): List<PurchaseRow> =
        ledger()?.groups.orEmpty().flatMap { it.rows }.filterIsInstance<PurchaseRow>()

    /** Proves a name nothing matches makes a custom item, and Add keeps it in the group it was added to. */
    @Test
    fun aCustomItemIsAddedToTheGroupItWasAddedTo() {
        open()
        compose.onNodeWithTag(ledgerAddTag("9001#1")).performScrollTo().performClick()
        compose.waitForTag(PURCHASE_EDITOR)
        compose.onNodeWithTag(PURCHASE_NAME).performTextInput("A made-up trinket")
        compose.waitForText(PurchaseText.CUSTOM_NOTE)
        compose.onNodeWithTag(PURCHASE_PRICE).performScrollTo().performTextInput("2 gp")
        compose.onNodeWithTag(PURCHASE_FINISH).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { screen.ledger.editing.value == LedgerEditing.None }
        compose.waitUntil(TIMEOUT_MILLIS) {
            purchases().any { it.purchase.name == "A made-up trinket" && it.purchase.unitPrice == 200L }
        }
        val added = purchases().first { it.purchase.name == "A made-up trinket" }
        compose.waitForTag(ledgerRowTag("9001#1", "purchase-${added.purchaseId}"))
    }

    /** Proves editing keeps the purchase and saves what changed: one more of it. */
    @Test
    fun editingAPurchaseSavesItsNewQuantity() {
        open()
        val row = ledgerRowTag("start", "purchase-$longsword")
        compose.waitForTag(row)
        compose.onNodeWithTag(row).performScrollTo().performClick()
        compose.waitForTag(PURCHASE_EDITOR)
        compose.onNodeWithTag(PURCHASE_NAME).assertTextContains("Longsword")
        compose.onNodeWithTag(QUANTITY_UP).performScrollTo().performClick()
        compose.onNodeWithTag(PURCHASE_FINISH).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT_MILLIS) {
            purchases().firstOrNull { it.purchaseId == longsword }?.purchase?.quantity == 2
        }
    }

    /** Proves the money field keeps an adventure's gold typed by hand, read as gold pieces. */
    @Test
    fun anAdventuresGoldTypedIsKept() {
        open()
        val earned = ledgerRowTag("9001#1", "earned")
        compose.waitForTag(earned)
        val label = ledger()?.groups?.first { it.id == "9001#1" }?.rows?.filterIsInstance<OpeningRow>()
            ?.first()?.field?.label.orEmpty()
        val field = compose.onNodeWithTag(moneyFieldTag(label))
        field.performScrollTo().performTextClearance()
        field.performTextInput("12")
        field.performImeAction()
        compose.waitUntil(TIMEOUT_MILLIS) {
            ledger()?.groups?.first { it.id == "9001#1" }?.rows?.filterIsInstance<OpeningRow>()
                ?.first()?.field?.amount == 1_200L
        }
    }

    /** Proves the menu's Link opens the picker, and a boon chosen there covers the purchase. */
    @Test
    fun aBoonChosenInThePickerLinksThePurchase() {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        AppLaunch.app.appScreen.browser.select(zix)
        compose.waitForTag(CHARACTER_HEADING)
        screen.ledger.unlink(zix, drone)
        compose.waitUntil(TIMEOUT_MILLIS) { linkOf(drone) == null && purchases().isNotEmpty() }
        compose.onNodeWithTag(ledgerMenuTag(drone)).performScrollTo().performClick()
        compose.onNodeWithTag(ledgerChoiceTag(drone, LedgerText.LINK)).performClick()
        compose.waitForTag(LINK_PICKER)
        compose.onNode(hasText("Drift Beacon") and hasAnyAncestor(hasTestTag(LINK_PICKER)), useUnmergedTree = true)
            .performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { linkOf(drone)?.kind == AccessLink.Kind.Boon }
        compose.waitForNoTag(LINK_PICKER)
    }

    private fun linkOf(purchaseId: String): AccessLink? =
        purchases().firstOrNull { it.purchaseId == purchaseId }?.purchase?.accessLink

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
