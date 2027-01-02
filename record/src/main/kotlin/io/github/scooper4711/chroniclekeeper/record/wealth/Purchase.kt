package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.storage.SecondInstantSerializer
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How freely an item can be bought: only common items need no Access. */
@Serializable
enum class Rarity {
    @SerialName("common") Common,
    @SerialName("uncommon") Uncommon,
    @SerialName("rare") Rare,
    @SerialName("unique") Unique;

    companion object {
        /**
         * Reads a rarity from the item data; anything unknown counts as uncommon, so it is marked rather than
         * passed as common.
         */
        fun parse(text: String): Rarity {
            val lowercase = text.lowercase(Locale.ROOT)
            return entries.firstOrNull { it.name.lowercase(Locale.ROOT) == lowercase } ?: Uncommon
        }
    }
}

/**
 * Something a character bought, and its sale if it was sold (R5.3, R5.4). The item's name, level, rarity and price
 * are copied in, so the row reads the same without the item data or after it changes.
 *
 * Build one with `Purchase(...)`, which keeps `addedAt` to the whole second; the primary constructor is private so
 * that no purchase holds a fraction of a second the saved file would lose. `copy` is private too: a purchase is
 * changed through the named functions below, and `addedOn` keeps the date it is given.
 */
/** What a purchase is: the item's ID in the item data (empty for one typed by hand), its name, level and rarity. */
data class PurchaseItem(val id: String, val name: String, val level: Int, val rarity: Rarity)

@ConsistentCopyVisibility
@Serializable
data class Purchase private constructor(
    val id: String,
    /** The item's ID in the item data; empty for an item typed by hand. */
    val itemID: String = "",
    val name: String,
    val level: Int = 0,
    val rarity: Rarity = Rarity.Common,
    /** The price of one, in copper. */
    val unitPrice: Long,
    val quantity: Int = 1,
    /** The `PlayedSession.keyWithinCharacter` of the adventure it was bought after; empty for starting gold. */
    val boughtAfter: String = "",
    /** The key of the adventure it was sold after; null while the character still has it. */
    val soldAfter: String? = null,
    /** When it was added, which orders the purchases made after the same adventure. */
    @Serializable(with = SecondInstantSerializer::class)
    val addedAt: Instant = DISTANT_PAST,
    /**
     * The boon or Chronicle Sheet the user says makes it legal (R5.10); null when it has none. Selling the purchase
     * keeps it.
     */
    val accessLink: AccessLink? = null
) {
    /** What it cost, in copper. */
    val cost: Long
        get() = unitPrice * quantity.toLong()

    /** What selling it gives back: half of what was paid ("Selling Gear"), rounded down to the copper. */
    val saleValue: Long
        get() = cost / 2

    val isSold: Boolean
        get() = soldAfter != null

    /** The same purchase with a new ID. */
    fun withID(id: String): Purchase = copy(id = id)

    /** The same purchase in another quantity. */
    fun withQuantity(quantity: Int): Purchase = copy(quantity = quantity)

    /** The same purchase of another rarity. */
    fun withRarity(rarity: Rarity): Purchase = copy(rarity = rarity)

    /** The same purchase added at another moment, which is kept as given. */
    fun addedOn(addedAt: Instant): Purchase = copy(addedAt = addedAt)

    /** The purchase bought after another adventure, and sold after `soldAfter` (null while it is kept). */
    fun movedTo(boughtAfter: String, soldAfter: String?): Purchase =
        copy(boughtAfter = boughtAfter, soldAfter = soldAfter)

    /** The purchase sold after an adventure. */
    fun soldAt(after: String): Purchase = copy(soldAfter = after)

    /** The purchase with its sale taken back. */
    fun unsold(): Purchase = copy(soldAfter = null)

    /** What the purchase is: the item, as the editor shows it. */
    val item: PurchaseItem
        get() = PurchaseItem(itemID, name, level, rarity)

    /**
     * The purchase as the editor leaves it: another item, price or quantity. Its ID, its group, its sale and its
     * link are kept.
     */
    fun described(item: PurchaseItem, unitPrice: Long, quantity: Int): Purchase = copy(
        itemID = item.id, name = item.name, level = item.level, rarity = item.rarity, unitPrice = unitPrice,
        quantity = quantity
    )

    /** The purchase made legal by a boon or Chronicle Sheet. */
    fun linked(to: AccessLink): Purchase = copy(accessLink = to)

    /** The purchase without the boon or Chronicle Sheet that made it legal. */
    fun unlinked(): Purchase = copy(accessLink = null)

    companion object {
        /**
         * The date of a purchase saved without one: the Apple app's distant past ("0001-01-01T00:00:00Z"), which
         * survives a save and a read unchanged.
         */
        val DISTANT_PAST: Instant = Instant.parse("0001-01-01T00:00:00Z")

        /** What the editor and a file take. No item of the games is above level 30. */
        val QUANTITIES = 1..999
        val LEVELS = 0..30

        /** A new purchase; `addedAt` is cut to the whole second, so it reads back equal from the saved file. */
        operator fun invoke(
            id: String = UUID.randomUUID().toString(),
            itemID: String = "",
            name: String,
            level: Int = 0,
            rarity: Rarity = Rarity.Common,
            unitPrice: Long,
            quantity: Int = 1,
            boughtAfter: String = "",
            addedAt: Instant = Instant.now()
        ): Purchase = Purchase(
            id = id,
            itemID = itemID,
            name = name,
            level = level,
            rarity = rarity,
            unitPrice = unitPrice,
            quantity = quantity,
            boughtAfter = boughtAfter,
            addedAt = addedAt.truncatedTo(ChronoUnit.SECONDS)
        )
    }
}
