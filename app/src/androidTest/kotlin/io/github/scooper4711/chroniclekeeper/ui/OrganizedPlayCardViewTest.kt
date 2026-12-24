package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The ID card view hosted on a trimmed, made-up card PDF: the picture, a tap that copies the player's number to a
 * stand-in clipboard, the note it shows, a card with no number, and the sheet around it.
 */
@RunWith(AndroidJUnit4::class)
class OrganizedPlayCardViewTest {
    @get:Rule
    val compose = createComposeRule()

    private val clipboard = MemoryClipboard()
    private val card = CardFixture.trimmedCard()
    private var dismissals = 0

    private fun show(number: String?) = compose.setContent {
        CompositionLocalProvider(LocalTextClipboard provides clipboard) { OrganizedPlayCardView(card, number) }
    }

    /** Waits until the card's middle is the picture's gray, not the white box a card is until it is drawn. */
    private fun waitForThePicture() = compose.waitUntil(TIMEOUT_MILLIS) {
        val image = compose.onNodeWithTag(CARD_FACE).captureToImage().toPixelMap()
        image[image.width / 2, image.height / 2].green < PAPER
    }

    @Test
    fun thePictureShowsTheCardWithTheNumberInItsDescription() {
        show("123456")
        waitForThePicture()
        compose.onNodeWithTag(CARD_FACE).assertIsDisplayed()
            .assertContentDescriptionEquals("Your Organized Play ID card, ID #123456")
    }

    /** The line is for the eye: the card itself tells a screen reader, so the line has no semantics to find. */
    @Test
    fun aCardWithANumberHasALineUnderItThatCopiesTheNumberToo() {
        var number by mutableStateOf<String?>(null)
        compose.setContent {
            CompositionLocalProvider(LocalTextClipboard provides clipboard) {
                OrganizedPlayCardView(card, number, Modifier.testTag("whole"))
            }
        }
        val without = compose.onNodeWithTag("whole").getUnclippedBoundsInRoot().height
        number = "123456"
        compose.waitForIdle()
        assertTrue(compose.onNodeWithTag("whole").getUnclippedBoundsInRoot().height > without)
        compose.onNodeWithTag("whole").performTouchInput { click(bottomCenter - Offset(0f, 12.dp.toPx())) }
        assertEquals(listOf("123456"), clipboard.copied)
    }

    @Test
    fun aTapCopiesTheNumberAndShowsTheNote() {
        show("123456")
        compose.onNodeWithTag(CARD_FACE).assertHasClickAction().performClick()
        assertEquals(listOf("123456"), clipboard.copied)
        compose.onNodeWithText("Copied your ID, 123456").assertIsDisplayed()
    }

    @Test
    fun theNoteIsAPoliteLiveRegionWithTheLongerAnnouncement() {
        show("123456")
        compose.onNodeWithTag(CARD_FACE).performClick()
        val polite = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onNode(hasContentDescription("Copied your Organized Play ID, 123456") and polite).assertIsDisplayed()
    }

    @Test
    fun aCardWithNoNumberIsOnlyAPictureAndCopiesNothing() {
        show(null)
        compose.onNodeWithTag(CARD_FACE).assertHasNoClickAction()
            .assertContentDescriptionEquals("Your Organized Play ID card")
        compose.onNodeWithTag(CARD_FACE).performClick()
        assertTrue(clipboard.copied.isEmpty())
        assertTrue(compose.onAllNodesWithText("Copied", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun theSheetShowsItsTitleAndDoneDismissesIt() {
        compose.setContent {
            CompositionLocalProvider(LocalTextClipboard provides clipboard) {
                OrganizedPlayCardSheet(card, "Your Organized Play Card", "123456") { dismissals++ }
            }
        }
        compose.onNodeWithText("Your Organized Play Card").assertIsDisplayed()
        compose.onNodeWithTag(CARD_FACE).assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        assertEquals(1, dismissals)
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        /** A green channel (0 to 1) below this is not the white of a card that is not drawn yet. */
        const val PAPER = 0.8f
    }
}
