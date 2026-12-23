package io.github.scooper4711.chroniclekeeper.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemIconTable
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The item icons in the app's assets (`ItemIcons`): the table of which item has which, and each picture read once. */
class ItemIcons(private val table: ItemIconTable, private val assets: AssetManager?) {
    private val pictures = ConcurrentHashMap<String, ImageBitmap>()

    /** The picture of the item with this ID; null for a custom item, one without an icon, or one that can't be read. */
    fun picture(itemId: String): ImageBitmap? {
        val file = table.icon(itemId) ?: return null
        return pictures[file] ?: read(file)?.also { pictures[file] = it }
    }

    private fun read(file: String): ImageBitmap? = try {
        assets?.open("$ICONS/$file")?.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    } catch (missing: IOException) {
        null
    }

    companion object {
        val None = ItemIcons(ItemIconTable(""), null)
    }
}

/** What the app knows about items: the prices the purchase editor suggests from, and the icons. */
class ItemData(val prices: ItemPriceList, val icons: ItemIcons) {
    companion object {
        val None = ItemData(ItemPriceList(emptyList()), ItemIcons.None)

        @Volatile
        private var kept: ItemData? = null

        /** Reads the item data once per process: thousands of items, so never on the main thread. */
        suspend fun read(assets: AssetManager): ItemData = kept ?: withContext(Dispatchers.IO) {
            load(assets).also { kept = it }
        }

        /** The build checks both files (`checkBundle`). Should one be missing all the same, the ledger still opens. */
        private fun load(assets: AssetManager): ItemData = try {
            val prices = ItemPriceList.fromJson(text(assets, "items/items.json"))
            val icons = ItemIcons(ItemIconTable(text(assets, "$ICONS/item-icons.tsv")), assets)
            ItemData(prices, icons)
        } catch (missing: IOException) {
            None
        }

        private fun text(assets: AssetManager, path: String): String =
            assets.open(path).bufferedReader().use { it.readText() }
    }
}

/** The item icons, for `ItemIcon`. */
val LocalItemIcons = compositionLocalOf { ItemIcons.None }

/** Gives the ledger the app's item data as soon as it is read; until then no item is suggested and none has an icon. */
@Composable
fun ItemDataProvider(content: @Composable () -> Unit) {
    val assets = LocalContext.current.applicationContext.assets
    val data by produceState(ItemData.None, assets) { value = ItemData.read(assets) }
    CompositionLocalProvider(LocalItemPrices provides data.prices, LocalItemIcons provides data.icons) { content() }
}

private const val ICONS = "item-icons"
