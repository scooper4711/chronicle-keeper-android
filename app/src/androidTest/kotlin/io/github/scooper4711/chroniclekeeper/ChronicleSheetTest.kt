package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.device.pdf.DemoPdf
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetField
import io.github.scooper4711.chroniclekeeper.screens.ChronicleItem
import io.github.scooper4711.chroniclekeeper.screens.ChronicleSheetState
import io.github.scooper4711.chroniclekeeper.ui.ADD_CHRONICLE
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.CHRONICLE_MENU
import io.github.scooper4711.chroniclekeeper.ui.CHRONICLE_PAGES
import io.github.scooper4711.chroniclekeeper.ui.CHRONICLE_SECTION
import io.github.scooper4711.chroniclekeeper.ui.CONFIRMATION
import io.github.scooper4711.chroniclekeeper.ui.CONFIRMATION_CANCEL
import io.github.scooper4711.chroniclekeeper.ui.CONFIRMATION_KEEP
import io.github.scooper4711.chroniclekeeper.ui.CONFIRMATION_TITLE
import io.github.scooper4711.chroniclekeeper.ui.ROTATE_RIGHT
import io.github.scooper4711.chroniclekeeper.ui.SESSION_DETAIL
import io.github.scooper4711.chroniclekeeper.ui.SHEET_PAGE
import io.github.scooper4711.chroniclekeeper.ui.SHEET_READING_SUMMARY
import io.github.scooper4711.chroniclekeeper.ui.adventureRowTag
import io.github.scooper4711.chroniclekeeper.ui.chronicleItemTag
import io.github.scooper4711.chroniclekeeper.ui.sheetFieldTag
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A session's chronicle sheet on the demo account, on a device: the section, the way to add a sheet, the confirmation
 * slot and what Keep and Remove leave on the page. The system's document picker can't be driven, so the PDF is given
 * to the page's screen as the picker would. The confirmation drawn is the placeholder (package E5b draws the real one).
 */
@RunWith(AndroidJUnit4::class)
class ChronicleSheetTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val valeria = "123456-2001"
    private val screen
        get() = AppLaunch.app.appScreen.browser.characterPage

    /** Valeria's oldest session, which has no sheet in the demo. */
    private val withoutSheet
        get() = AppLaunch.demoRoster.characters.first { it.id == valeria }.sessions.last().id

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun openValeria() {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        compose.onNodeWithText("Valeria Stonebrook").performClick()
        compose.waitForTag(CHARACTER_HEADING)
        compose.waitForTag(adventureRowTag(0))
    }

    private fun openSessionWithoutSheet() {
        screen.openSession(withoutSheet)
        compose.waitForTag(SESSION_DETAIL)
        compose.waitForTag(CHRONICLE_SECTION)
    }

    private fun attachMadeUpSheet() {
        screen.chronicle.attach(valeria, withoutSheet, DemoPdf.page("A made-up chronicle sheet"))
        compose.waitForTag(CONFIRMATION)
    }

    @Test
    fun theCharactersPageOffersToAddAChronicleAheadOfItsReport() {
        openValeria()
        compose.onNodeWithTag(ADD_CHRONICLE).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(ChronicleSheetState.NO_SHEET).assertIsDisplayed()
    }

    @Test
    fun aSessionWithoutASheetInvitesTheUserToAttachOne() {
        openValeria()
        openSessionWithoutSheet()
        compose.onNodeWithText(ChronicleSheetState.INVITATION).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(CHRONICLE_MENU).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(ChronicleSheetState.TITLE).assertIsDisplayed()
    }

    @Test
    fun aPdfGivenToTheScreenOpensTheConfirmationAndCancelClosesItWithNothingKept() {
        openValeria()
        openSessionWithoutSheet()
        attachMadeUpSheet()
        compose.onNodeWithTag(CONFIRMATION_TITLE).assertIsDisplayed()
        compose.onNodeWithTag(CONFIRMATION_CANCEL).performClick()
        compose.waitForNoTag(CONFIRMATION)
        compose.onNodeWithText(ChronicleSheetState.INVITATION).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun keepShowsTheSheetsSectionWithItsPagesAndRemoveTakesItAway() {
        openValeria()
        openSessionWithoutSheet()
        attachMadeUpSheet()
        compose.onNodeWithTag(CONFIRMATION_KEEP).performClick()
        compose.waitForNoTag(CONFIRMATION)
        compose.waitForTag(CHRONICLE_PAGES)
        compose.onNodeWithTag(SHEET_READING_SUMMARY).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(CHRONICLE_MENU).performClick()
        compose.onNodeWithTag(chronicleItemTag(ChronicleItem.Remove)).performClick()
        compose.waitForNoTag(CHRONICLE_PAGES)
        compose.onNodeWithText(ChronicleSheetState.INVITATION).performScrollTo().assertIsDisplayed()
    }

    /** Proves the confirmation draws the page and its fields, and keeps what is typed in them. */
    @Test
    fun aValueTypedInTheConfirmationIsKeptWithTheSheet() {
        openValeria()
        openSessionWithoutSheet()
        attachMadeUpSheet()
        compose.onNodeWithTag(SHEET_PAGE).assertIsDisplayed()
        compose.onNodeWithContentDescription(ROTATE_RIGHT).performClick()
        compose.onNodeWithTag(sheetFieldTag(SheetField.Xp)).performScrollTo().performTextInput("4")
        compose.onNodeWithTag(CONFIRMATION_KEEP).performClick()
        compose.waitForNoTag(CONFIRMATION)
        // The section's reading summary, "From the sheet: ... 4 XP ...", says the typed value was kept.
        compose.waitUntil(KEPT_MILLIS) {
            compose.onAllNodes(hasText("4 XP", substring = true), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val KEPT_MILLIS = 10_000L
    }
}
