package io.github.scooper4711.chroniclekeeper

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.screens.LedgerEditing
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.LEDGER_BALANCE
import io.github.scooper4711.chroniclekeeper.ui.PURCHASE_CANCEL
import io.github.scooper4711.chroniclekeeper.ui.PURCHASE_EDITOR
import io.github.scooper4711.chroniclekeeper.screens.Folds
import io.github.scooper4711.chroniclekeeper.ui.PreferenceFolds
import io.github.scooper4711.chroniclekeeper.ui.LEDGER_SECTION
import io.github.scooper4711.chroniclekeeper.ui.sectionToggleTag
import io.github.scooper4711.chroniclekeeper.ui.ledgerAddTag
import io.github.scooper4711.chroniclekeeper.ui.ledgerChoiceTag
import io.github.scooper4711.chroniclekeeper.ui.ledgerGroupTag
import io.github.scooper4711.chroniclekeeper.ui.ledgerMenuTag
import io.github.scooper4711.chroniclekeeper.ui.ledgerRowTag
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The ledger on the demo account: Valeria's section with its balance, groups and purchases, a row's menu that moves a
 * purchase to another group, a purchase's tap that opens the editor's slot, and a fold that is kept. Each test selects
 * the character through the browser's screen, as a tap on the sidebar would.
 */
@RunWith(AndroidJUnit4::class)
class LedgerSectionTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val valeria = "123456-2001"
    private val morrow = "123456-2003"
    private val longsword = "demo-longsword"

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun startWithNoFoldsKept() {
        for (file in listOf(PreferenceFolds.LEDGER, PreferenceFolds.SECTIONS)) {
            context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @After
    fun leaveTheDemo() {
        AppLaunch.reset()
        startWithNoFoldsKept()
    }

    private fun open(characterId: String) {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        AppLaunch.app.appScreen.browser.select(characterId)
        compose.waitForTag(CHARACTER_HEADING)
    }

    private fun purchaseRow(group: String) = ledgerRowTag(group, "purchase-$longsword")

    /** Proves the section is drawn for a character with a ledger: its balance, a group's title and a purchase. */
    @Test
    fun aCharacterWithALedgerShowsItsBalanceItsGroupsAndAPurchase() {
        open(valeria)
        compose.waitForTag(LEDGER_BALANCE)
        compose.onNode(
            hasText("96 gp") and hasAnyAncestor(hasTestTag(LEDGER_BALANCE)), useUnmergedTree = true
        ).assertExists()
        compose.onNodeWithTag(ledgerGroupTag("start")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(ledgerGroupTag("9004#4")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(purchaseRow("start")).performScrollTo()
        compose.onNode(
            hasText("Longsword") and hasAnyAncestor(hasTestTag(purchaseRow("start"))), useUnmergedTree = true
        ).assertExists()
    }

    /** Proves a row's menu reaches the store: the purchase leaves its group and shows in the one chosen. */
    @Test
    fun aRowsMenuMovesAPurchaseToAnotherGroup() {
        open(valeria)
        compose.waitForTag(purchaseRow("start"))
        compose.onNodeWithTag(ledgerMenuTag(longsword)).performScrollTo().performClick()
        compose.onNodeWithTag(ledgerChoiceTag(longsword, "Move To")).performClick()
        compose.onNodeWithTag(ledgerChoiceTag(longsword, "9002#2")).performClick()
        compose.waitForTag(purchaseRow("9002#2"))
        compose.waitForNoTag(purchaseRow("start"))
    }

    /** Proves the editor is where a tap on a purchase and "Add Purchase" put it, and that Cancel closes it. */
    @Test
    fun aTapOnAPurchaseAndAddPurchaseOpenTheEditorsSlotAndCancelClosesIt() {
        open(valeria)
        compose.waitForTag(purchaseRow("start"))
        val screen = AppLaunch.app.appScreen.browser.characterPage.ledger
        compose.onNodeWithTag(purchaseRow("start")).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { screen.editing.value == LedgerEditing.Editing(valeria, longsword) }
        compose.onNodeWithTag(PURCHASE_CANCEL).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { screen.editing.value == LedgerEditing.None }
        compose.onNodeWithTag(ledgerAddTag("9001#1")).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { screen.editing.value == LedgerEditing.Adding(valeria, "9001#1") }
        compose.onNodeWithTag(PURCHASE_EDITOR).performScrollTo().assertIsDisplayed()
    }

    /**
     * Proves a fold is kept per character and group while leaving the page, and that the demo's folds stay out of the
     * user's preferences.
     */
    @Test
    fun aFoldedGroupStaysFoldedAfterLeavingAndReopeningThePage() {
        open(valeria)
        val earned = ledgerRowTag("9001#1", "earned")
        compose.waitForTag(earned)
        compose.onNodeWithTag(ledgerGroupTag("9001#1")).performScrollTo().performClick()
        compose.waitForNoTag(earned)
        AppLaunch.app.appScreen.browser.select(morrow)
        compose.waitForText("Morrow Ashgrove")
        AppLaunch.app.appScreen.browser.select(valeria)
        compose.waitForTag(ledgerGroupTag("9001#1"))
        compose.onNodeWithTag(earned).assertDoesNotExist()
        // The demo keeps its folds in memory (#52's rule: the demo writes nothing of the user's).
        assertFalse(PreferenceFolds(context, PreferenceFolds.LEDGER).isFolded(Folds.ledgerKey(valeria, "9001#1")))
    }

    /** A section's fold is one for every character, as the Swift keeps it, and the demo's stays in memory too (#98). */
    @Test
    fun aFoldedSectionStaysFoldedOnAnotherCharactersPage() {
        open(valeria)
        compose.onNodeWithTag(sectionToggleTag(LEDGER_SECTION)).performScrollTo().performClick()
        compose.waitForNoTag(ledgerGroupTag("9001#1"))
        AppLaunch.app.appScreen.browser.select(morrow)
        compose.waitForText("Morrow Ashgrove")
        compose.onNodeWithTag(sectionToggleTag(LEDGER_SECTION)).performScrollTo()
        compose.onNodeWithTag(ledgerGroupTag("start")).assertDoesNotExist()
        assertFalse(PreferenceFolds(context, PreferenceFolds.SECTIONS).isFolded(Folds.sectionKey(LEDGER_SECTION)))
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
