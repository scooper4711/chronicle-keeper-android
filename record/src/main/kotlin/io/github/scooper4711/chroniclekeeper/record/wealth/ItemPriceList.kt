package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import java.util.Locale
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Which game's item data an item comes from. */
enum class ItemGame(val rawValue: String) {
    Pathfinder("pf2e"),
    Starfinder("sf2e");

    companion object {
        /** The game whose items a campaign buys; null for a campaign without a ledger. */
        fun of(campaign: Campaign): ItemGame? = when (campaign) {
            Campaign.Pathfinder2 -> Pathfinder
            Campaign.Starfinder2 -> Starfinder
            else -> null
        }

        /** The game with this code in the item data. */
        fun of(rawValue: String): ItemGame? = entries.firstOrNull { it.rawValue == rawValue }
    }
}

/** An item with a price, as the import writes it to `items.json`. */
data class PricedItem(
    val id: String,
    val game: ItemGame,
    val name: String,
    val level: Int,
    /** The price of one batch, in copper. */
    val price: Long,
    /** How many come for that price (ammunition and the like); 1 for most items. */
    val batchSize: Int = 1,
    val rarity: Rarity = Rarity.Common,
    val source: String = ""
) {
    /**
     * The name a purchase of it carries: "Sample Taper (10)" for an item sold in batches, since its price and a
     * purchase's quantity count batches, not single items.
     */
    val purchaseName: String
        get() = if (batchSize > 1) "$name ($batchSize)" else name

    /** A new purchase of this item; `quantity` counts batches. */
    fun purchase(after: String, quantity: Int = 1): Purchase = Purchase(
        itemID = id, name = purchaseName, level = level, rarity = rarity, unitPrice = price, quantity = quantity,
        boughtAfter = after
    )
}

/**
 * The items a purchase can be picked from, searched as the user types (R5.3).
 *
 * `record/` has no bundle to look in: the list is made from the TEXT of `items.json` (`fromJson`), which the app
 * hands over. The Swift's `bundled` list, which reads `Items/items.json` from its resources, and its `licensesFolder`
 * (the ORC and OGL notices beside the list) are left out: the app's About screen owns the licenses.
 */
class ItemPriceList(val items: List<PricedItem>) {
    private val byID: Map<String, PricedItem> = buildMap {
        // The first item with an ID wins, as the Swift's `uniquingKeysWith: { first, _ in first }`.
        for (item in items) if (item.id !in this) put(item.id, item)
    }

    /** The item with this ID, as a picked purchase names it; null when the item data has none. */
    fun item(id: String): PricedItem? = byID[id]

    /** Items of the game whose name has every typed word, those starting with the text first, then by name. */
    fun suggestions(text: String, game: ItemGame, limit: Int = 8): List<PricedItem> {
        val query = PageText.trimmedOfSpaces(text).lowercase(Locale.ROOT)
        val words = query.split(" ").filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val matches = items.filter { item ->
            val name = item.name.lowercase(Locale.ROOT)
            item.game == game && words.all { name.contains(it) }
        }
        return matches.sortedWith { first, second -> comesBefore(first, second, query) }.take(limit)
    }

    /**
     * Names starting with the query first, then by name, then by level. Names compare by UTF-16 unit where Swift's
     * String compares by Unicode scalar: the same for names inside the Basic Multilingual Plane.
     */
    private fun comesBefore(first: PricedItem, second: PricedItem, query: String): Int {
        val firstName = first.name.lowercase(Locale.ROOT)
        val secondName = second.name.lowercase(Locale.ROOT)
        val firstStarts = firstName.startsWith(query)
        val secondStarts = secondName.startsWith(query)
        if (firstStarts != secondStarts) return if (firstStarts) -1 else 1
        val byName = firstName.compareTo(secondName)
        return if (byName != 0) byName else first.level.compareTo(second.level)
    }

    companion object {
        // The item data comes from outside the app, so it has a `Json` of its own that ignores keys it doesn't know.
        private val itemData = Json { ignoreUnknownKeys = true }

        /**
         * The list in the text of `items.json`: an array of items with the keys `id`, `game` ("pf2e" or "sf2e"),
         * `name`, `level`, `price` (copper), `batchSize`, `rarity` and `source`. As in the Swift, a list that can't
         * be read at all (not JSON, a key missing, an unknown game) is an empty one; an unknown rarity only reads
         * as uncommon.
         */
        fun fromJson(text: String): ItemPriceList = try {
            val wire = itemData.decodeFromString(ListSerializer(WireItem.serializer()), text)
            ItemPriceList(wire.map { it.toItem() })
        } catch (unreadable: SerializationException) {
            ItemPriceList(emptyList())
        } catch (unreadable: IllegalArgumentException) {
            ItemPriceList(emptyList())
        }
    }
}

/** An item as `items.json` has it. Not saved by the app, so not one of the saved types. */
@Serializable
private class WireItem(
    val id: String,
    val game: String,
    val name: String,
    val level: Int,
    val price: Long,
    val batchSize: Int,
    val rarity: String,
    val source: String
) {
    fun toItem(): PricedItem = PricedItem(
        id = id,
        game = ItemGame.of(game) ?: throw SerializationException("Reading item $id: unknown game \"$game\""),
        name = name,
        level = level,
        price = price,
        batchSize = batchSize,
        rarity = Rarity.parse(rarity),
        source = source
    )
}
