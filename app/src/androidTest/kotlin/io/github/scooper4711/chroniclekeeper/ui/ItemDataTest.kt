package io.github.scooper4711.chroniclekeeper.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.PricedItem
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import io.github.scooper4711.chroniclekeeper.screens.PurchaseDraft
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The item data in the app's own assets, which a test build has from the made-up sample (`bundle/sample`). */
@RunWith(AndroidJUnit4::class)
class ItemDataTest {
    @get:Rule
    val compose = createComposeRule()

    private val rope = "sample/rope"
    private val charm = PricedItem(
        "sample/charm", ItemGame.Pathfinder, "Practice Charm of the Long Afternoon", level = 5, price = 12_500,
        rarity = Rarity.Rare
    )

    /** Proves the assets are where the app looks, and that the device reads the icons' kind of picture. */
    @Test
    fun theItemsAndTheirIconsAreRead() = runBlocking {
        val data = ItemData.read(ApplicationProvider.getApplicationContext<Context>().assets)
        assertEquals("Practice Rope", data.prices.item(rope)?.name)
        assertEquals(64, data.icons.picture(rope)?.width)
        assertNotNull(data.icons.picture("sample/tapers"))
        // One without an icon, and a custom item.
        assertNull(data.icons.picture("sample/charm"))
        assertNull(data.icons.picture(""))
    }

    /** Proves the editor suggests from them: a tap on a suggestion fills its price. */
    @Test
    fun aSuggestionFillsThePrice() {
        compose.setContent {
            ItemDataProvider {
                CompositionLocalProvider(LocalItemGame provides ItemGame.Pathfinder) {
                    PurchaseEditor(Purchase(name = "", unitPrice = 0, boughtAfter = ""), onSave = {}, onCancel = {})
                }
            }
        }
        compose.onNodeWithTag(PURCHASE_NAME).performTextInput("practice ro")
        compose.waitUntil { compose.onAllNodes(hasSuggestion).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(suggestionTag(rope)).performClick()
        compose.onNodeWithTag(PURCHASE_NAME).assertTextContains("Practice Rope")
        compose.onNodeWithTag(PURCHASE_PRICE).assertTextContains("0.05", substring = true)
    }

    /** On a narrow phone a long name keeps its words whole: beside its facts it broke into eight lines. */
    @Test
    fun aLongNameIsNotBrokenUpOnANarrowPhone() {
        compose.setContent {
            val rows = listOf(PurchaseDraft.SuggestionRow.of(charm, Currency.Gold, Locale.US))
            Box(Modifier.width(300.dp)) { ItemSuggestions(rows) {} }
        }
        val name = compose.onNodeWithText(charm.name, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("The name is ${name.height} high", name.height < 60.dp)
    }

    private val hasSuggestion = hasTestTag(suggestionTag(rope))
}
