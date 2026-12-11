package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.PricedItem
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.PurchaseItem
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import java.util.Locale

/**
 * What the purchase editor holds while the user adds or edits a purchase (`PurchaseEditor`, R5.3), as one value:
 * each change makes a new one, and the app module only draws it. Typing a name lists up to eight items from the item
 * data; picking one fills its price, level and rarity, and the price stays editable to override it. A name that
 * matches nothing is a custom item, with its own price, level and rarity.
 *
 * Not the Swift's: the price field holds `Money.editable`'s text (see `MoneyEntry`).
 */
data class PurchaseDraft(
    val initial: Purchase,
    val currency: Currency,
    /** The game whose items are suggested; null where the campaign has none, and then nothing is suggested. */
    val game: ItemGame?,
    /** The item as picked or typed; its name is the one picked, `name` is what the field holds. */
    val item: PurchaseItem,
    val quantity: Int,
    val name: String,
    val priceText: String,
    val suggestions: List<PricedItem>,
    private val items: ItemPriceList,
    private val locale: Locale
) {
    /** A new purchase is added; one that had a name is saved. */
    val isNew: Boolean
        get() = initial.name.isEmpty()

    val finishLabel: String
        get() = if (isNew) PurchaseText.ADD else PurchaseText.SAVE

    /** Typed by hand rather than picked: its level and rarity are the user's to set. */
    val isCustom: Boolean
        get() = item.id.isEmpty()

    /** The price typed, in copper; null while it doesn't read as money. */
    val price: Long?
        get() = Money.parse(priceText, currency, locale)

    val canFinish: Boolean
        get() = trimmedName.isNotEmpty() && price != null

    /** Says whose price this is: an override of the item data's, a custom item's, or nothing to say. */
    val priceNote: PriceNote?
        get() {
            val catalogPrice = catalogItem?.price
            val typed = price
            return when {
                catalogPrice != null && typed != null && typed != catalogPrice -> PriceNote.Overridden(
                    PurchaseText.overrides(Money.format(catalogPrice, currency, locale)),
                    PurchaseText.useCatalog(Money.format(catalogPrice, currency, locale)),
                    Money.editable(catalogPrice, currency, locale)
                )
                isUnmatched -> PriceNote.Custom
                else -> null
            }
        }

    /** The suggestions as their rows show them. */
    val suggestionRows: List<SuggestionRow>
        get() = suggestions.map { SuggestionRow.of(it, currency, locale) }

    /** The user typed in the name field: a name other than the picked item's makes it a custom item again. */
    fun typeName(text: String): PurchaseDraft {
        val changed = if (text != item.name) item.copy(id = "") else item
        return copy(item = changed, name = text).withSuggestions()
    }

    /** Picks an item: its name, price, level and rarity fill the draft. */
    fun pick(picked: PricedItem): PurchaseDraft = copy(
        item = PurchaseItem(picked.id, picked.purchaseName, picked.level, picked.rarity),
        name = picked.purchaseName,
        priceText = Money.editable(picked.price, currency, locale),
        suggestions = emptyList()
    )

    /** Return in the name field takes the first suggestion, when there is one. */
    fun pickFirst(): PurchaseDraft = suggestions.firstOrNull()?.let(::pick) ?: this

    fun setPriceText(text: String): PurchaseDraft = copy(priceText = text)

    /** "Qty": kept between 1 and 999, as the Swift's stepper and field allow. */
    fun setQuantity(quantity: Int): PurchaseDraft = copy(quantity = quantity.coerceIn(QUANTITIES))

    /** A custom item's level, between 0 and 30. */
    fun setLevel(level: Int): PurchaseDraft = copy(item = item.copy(level = level.coerceIn(LEVELS)))

    fun setRarity(rarity: Rarity): PurchaseDraft = copy(item = item.copy(rarity = rarity))

    /** "Add" or "Save": the purchase to keep, with the name trimmed and the price typed; null while it can't be. */
    fun finish(): Purchase? {
        val typed = price ?: return null
        if (trimmedName.isEmpty()) return null
        return initial.described(item.copy(name = trimmedName), typed, quantity)
    }

    private val trimmedName: String
        get() = name.trim()

    private val isShowingPickedItem: Boolean
        get() = item.id.isNotEmpty() && name == item.name

    /** A name typed that nothing in the item data matches: a custom item. */
    private val isUnmatched: Boolean
        get() = isCustom && trimmedName.isNotEmpty() && suggestions.isEmpty()

    /** The picked item as the item data has it, for its catalog price. */
    private val catalogItem: PricedItem?
        get() = if (isCustom) null else items.item(item.id)

    private fun withSuggestions(): PurchaseDraft {
        val found = if (game == null || isShowingPickedItem) emptyList() else items.suggestions(name, game)
        return copy(suggestions = found)
    }

    /** What the note under the price says. */
    sealed interface PriceNote {
        /** "Your price overrides the item data's 2 gp." with a button "Use 2 gp" that puts `catalogText` back. */
        data class Overridden(val text: String, val buttonLabel: String, val catalogText: String) : PriceNote

        data object Custom : PriceNote {
            const val TEXT = PurchaseText.CUSTOM_NOTE
        }
    }

    /** An item in the suggestions: name, rarity where it isn't common, level, and price for its batch. */
    data class SuggestionRow(val item: PricedItem, val rarity: String?, val level: String, val price: String) {
        companion object {
            fun of(item: PricedItem, currency: Currency, locale: Locale) = SuggestionRow(
                item = item,
                rarity = if (item.rarity == Rarity.Common) null else PurchaseText.rarity(item.rarity),
                level = PurchaseText.level(item.level),
                price = Money.format(item.price, currency, locale) +
                    if (item.batchSize > 1) PurchaseText.forBatch(item.batchSize) else ""
            )
        }
    }

    companion object {
        val QUANTITIES = 1..999
        val LEVELS = 0..30

        /** The editor opened on `initial`: an empty price for a new purchase, its own price for one edited. */
        fun of(
            initial: Purchase,
            currency: Currency,
            game: ItemGame?,
            items: ItemPriceList,
            locale: Locale = Locale.getDefault(Locale.Category.FORMAT)
        ) = PurchaseDraft(
            initial = initial,
            currency = currency,
            game = game,
            item = initial.item,
            quantity = initial.quantity,
            name = initial.name,
            priceText = if (initial.name.isEmpty()) "" else Money.editable(initial.unitPrice, currency, locale),
            suggestions = emptyList(),
            items = items,
            locale = locale
        )
    }
}

/** The editor's words, as the Swift's `PurchaseEditor` has them. */
object PurchaseText {
    const val ITEM = "Item"
    const val ITEM_PROMPT = "Item name"
    const val QUANTITY_SHORT = "Qty"
    const val QUANTITY = "Quantity"
    const val PRICE = "Price each"
    const val PRICE_PROMPT = "Price each, e.g. 0.05 gp"
    const val PRICE_LABEL = "Price of one"
    const val CANCEL = "Cancel"
    const val ADD = "Add"
    const val SAVE = "Save"
    const val RARITY = "Rarity"
    const val SUGGESTION_HINT = "Fills in the item's price and level"
    const val CUSTOM_NOTE =
        "Nothing in the item data matches: this is a custom item with your own price, level and rarity."

    fun overrides(catalogPrice: String) = "Your price overrides the item data's $catalogPrice."

    fun useCatalog(catalogPrice: String) = "Use $catalogPrice"

    fun level(level: Int) = "Level $level"

    fun itemLevel(level: Int) = "Item level: $level"

    fun forBatch(size: Int) = " for $size"

    /** "Uncommon", as the Swift's `rawValue.capitalized`. */
    fun rarity(rarity: Rarity): String = rarity.name
}
