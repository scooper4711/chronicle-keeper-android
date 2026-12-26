package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.screens.CharacterRowState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Parts of a character's page at the largest font size, as wide as a phone of 360 dp gives them (#120). */
@RunWith(AndroidJUnit4::class)
class LargeTextTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, LARGEST)) {
            Column(Modifier.width(PAGE)) { content() }
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    /** Proves the title keeps its line: beside the button it broke up over five. */
    @Test
    fun whatASectionHasBesideItsTitleGoesUnderIt() {
        show {
            val button = @Composable { Text("Add Chronicle...", Modifier.testTag(BUTTON)) }
            CollapsibleSection("Adventures (7)", "large-text", trailing = button) {}
        }
        val title = bounds(sectionToggleTag("large-text"))
        assertTrue("the button is beside the title", bounds(BUTTON).top >= title.bottom)
        assertTrue("the title takes several lines: ${title.height}", title.height <= 60.dp)
    }

    /** Proves the form's last choice and both buttons end inside the form, and "Uncommon" stays on one line. */
    @Test
    fun thePurchaseFormStaysOnTheScreen() {
        show { PurchaseEditor(Purchase(name = "", unitPrice = 0, boughtAfter = ""), onSave = {}, onCancel = {}) }
        compose.onNodeWithTag(PURCHASE_NAME).performTextInput("A made-up trinket")
        for (tag in listOf(PURCHASE_PRICE, PURCHASE_CANCEL, PURCHASE_FINISH)) {
            assertTrue("$tag runs off the form", bounds(tag).right <= PAGE)
        }
        val rarity = compose.onNodeWithText("Uncommon", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("Uncommon takes several lines: ${rarity.height}", rarity.height <= 50.dp)
        assertTrue("Uncommon runs off the form", rarity.right <= PAGE)
    }

    /** Proves a name in the list is laid out whole: beside the portrait it was cut to one line. */
    @Test
    fun aNameInTheListIsWhole() {
        val row = CharacterRowState(
            id = "123456-2001", name = LONG_NAME, initials = "BS", campaign = Campaign.Pathfinder2,
            portraitFileName = "", levelText = "Lv 3 \u00B7 4/12 XP", progress = 0.3, nextLevel = 4,
            claimable = null, unreported = "Includes 1 session"
        )
        show { CharacterRow(row, PortraitStore(File("none")), isSelected = false) {} }
        assertNameIsWhole()
    }

    /** Proves the header's facts start under the portrait, where the name has the page's width. */
    @Test
    fun theHeadersFactsGoUnderThePortrait() {
        show {
            HeaderArrangement(Modifier, portrait = { Box(Modifier.size(96.dp).testTag(PORTRAIT)) }) { Text(LONG_NAME) }
        }
        val name = compose.onNodeWithText(LONG_NAME, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("the name is beside the portrait", name.top >= bounds(PORTRAIT).bottom)
        assertNameIsWhole()
    }

    private fun assertNameIsWhole() {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(LONG_NAME, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertFalse("the name is cut", layout.hasVisualOverflow)
        for (line in 0 until layout.lineCount - 1) {
            val end = layout.getLineEnd(line)
            assertEquals("a word is broken after \"${LONG_NAME.take(end)}\"", ' ', LONG_NAME[end - 1])
        }
    }

    private companion object {
        const val LONG_NAME = "Bartholomew Stonebrook of Absalom"
        const val PORTRAIT = "large-text-portrait"
        const val LARGEST = 2f
        const val BUTTON = "large-text-button"
        val PAGE = 312.dp
    }
}
