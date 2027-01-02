package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import io.github.scooper4711.chroniclekeeper.record.wealth.currency
import io.github.scooper4711.chroniclekeeper.recordfiles.Amount
import io.github.scooper4711.chroniclekeeper.recordfiles.Cell
import io.github.scooper4711.chroniclekeeper.recordfiles.Column
import io.github.scooper4711.chroniclekeeper.recordfiles.LedgerPlace
import io.github.scooper4711.chroniclekeeper.recordfiles.PurchasesFile
import io.github.scooper4711.chroniclekeeper.recordfiles.PurchasesFile.Heading
import java.time.Instant

internal typealias PurchaseLine = AskedLine<PurchasesFile.Row>

internal val PurchasesFile.Row.names: AskedLine.Names
    get() = AskedLine.Names(number, character, item.value.orEmpty())

/** A line as the purchase it would be. */
internal data class PurchaseDraft(
    val line: PurchaseLine,
    val purchase: Purchase,
    val notes: List<LineNote>,
    val boughtAfter: Landing,
    val soldAfter: Landing?,
    /** The counted Chronicle numbers it was placed by. */
    val countedNumbers: List<Int>
)

/** Makes drafts of one character's lines. */
internal class PurchaseReader(
    private val character: CharacterRecord,
    private val game: ItemGame,
    private val items: ItemFinder,
    private val places: PlaceFinder,
    private val now: Instant
) {
    private class Price(val copper: Long, val isFromList: Boolean = false)

    private val currency = CampaignRules(character.campaign).currency

    fun draft(line: PurchaseLine): PurchaseDraft {
        val row = line.row
        // The places have answers of their own.
        val answered = listOfNotNull(Heading.BoughtAfter, Heading.SoldAfter, typedPrice(line)?.let { Heading.Price })
            .map { it.heading }
        row.troubles.firstOrNull { it.heading !in answered }?.let { throw LineStop(it) }
        val name = row.item.value ?: throw LineStop(WaitReason.Missing(Heading.Item.heading))
        val item = items.item(row.itemID.value, name, game)
        val price = price(line, item)
        val bought = places.place(
            PlaceFinder.Question(Heading.BoughtAfter, row.boughtAfter, row.boughtAfterID, line.answer.boughtAfter)
        )
        val sold = sale(line, notBefore = bought.landing.key)
        val purchase = purchase(line, item, price.copper)
            .movedTo(boughtAfter = bought.landing.key, soldAfter = sold?.landing?.key)
        return PurchaseDraft(
            line = line,
            purchase = purchase,
            notes = notes(row, item, price) + unknownIDs(row),
            boughtAfter = bought.landing,
            soldAfter = sold?.landing,
            countedNumbers = listOfNotNull(bought.countedNumber, sold?.countedNumber)
        )
    }

    private fun purchase(line: PurchaseLine, found: ItemFinder.Found?, price: Long): Purchase {
        val row = line.row
        val purchase = Purchase(
            id = line.ownID,
            itemID = found?.item?.id.orEmpty(),
            name = found?.name ?: line.names.text,
            level = row.level.value ?: found?.item?.level ?: 0,
            rarity = row.rarity.value ?: found?.item?.rarity ?: Rarity.Common,
            unitPrice = price,
            quantity = row.quantity.value ?: 1,
            addedAt = row.added.value ?: now
        )
        return row.accessLink?.let(purchase::linked) ?: purchase
    }

    private fun price(line: PurchaseLine, found: ItemFinder.Found?): Price {
        val said = typedPrice(line) ?: line.row.price.copper(currency, Heading.Price)
        return when {
            said != null -> Price(said)
            found == null -> throw LineStop(WaitReason.NeedsPrice)
            !found.hasCount -> throw LineStop(WaitReason.PriceIsForSeveral(found.item.batchSize))
            else -> Price(found.item.price, isFromList = true)
        }
    }

    /** What the player typed for the line, unless it is more than one amount may be. */
    private fun typedPrice(line: PurchaseLine): Long? =
        line.answer.price?.takeIf { it in 0..Money.LARGEST_AMOUNT * Money.copperPerUnitOf(currency) }

    private fun sale(line: PurchaseLine, notBefore: String): PlaceFinder.Found? {
        val row = line.row
        val asked =
            PlaceFinder.Question(Heading.SoldAfter, row.soldAfter, row.soldAfterID, line.answer.soldAfter, notBefore)
        return if (asked.isEmpty) null else places.place(asked)
    }

    private fun notes(row: PurchasesFile.Row, found: ItemFinder.Found?, price: Price): List<LineNote> {
        val lacksSome = row.level.value == null || row.rarity.value == null
        return listOfNotNull(
            LineNote.ListPrice.takeIf { price.isFromList },
            LineNote.NotInList.takeIf { found == null },
            LineNote.NoLevelOrRarity.takeIf { found == null && lacksSome }
        )
    }

    private fun unknownIDs(row: PurchasesFile.Row): List<LineNote> {
        val isPurchaseUnknown = row.purchaseID.value?.let { it !in character.settings.wealth.purchases } ?: false
        return listOfNotNull(
            Heading.PurchaseID.takeIf { isPurchaseUnknown },
            Heading.BoughtAfterID.takeIf { isPlaceUnknown(row.boughtAfterID) },
            Heading.SoldAfterID.takeIf { isPlaceUnknown(row.soldAfterID) }
        ).map { LineNote.UnknownID(it.heading) }
    }

    private fun isPlaceUnknown(id: Cell<String>): Boolean =
        id.value?.let { !places.isListed(LedgerPlace.key(it)) } ?: false
}

/** What gave access to the item, for a line from a file the app wrote. */
private val PurchasesFile.Row.accessLink: AccessLink?
    get() {
        val kind = accessKind.value ?: return null
        val source = accessID.value ?: return null
        return AccessLink(
            AccessLink.Kind(kind), source, accessSource.value.orEmpty(), accessCharacter.value.orEmpty()
        )
    }

/** Null for an empty cell; an amount the currency can't pay, such as half a tenth of a credit, can't be read. */
internal fun Cell<Amount>.copper(currency: Currency, column: Column): Long? {
    val amount = value ?: return null
    return amount.copper(currency) ?: throw LineStop(WaitReason.Unreadable(column.heading, "$amount"))
}
