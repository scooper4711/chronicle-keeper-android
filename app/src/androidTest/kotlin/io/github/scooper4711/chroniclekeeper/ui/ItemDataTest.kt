package io.github.scooper4711.chroniclekeeper.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The item data in the app's own assets, which a test build has from the made-up sample (`bundle/sample`). */
@RunWith(AndroidJUnit4::class)
class ItemDataTest {
    @get:Rule
    val compose = createComposeRule()

    private val rope = "sample/rope"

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

    private val hasSuggestion = hasTestTag(suggestionTag(rope))
}
