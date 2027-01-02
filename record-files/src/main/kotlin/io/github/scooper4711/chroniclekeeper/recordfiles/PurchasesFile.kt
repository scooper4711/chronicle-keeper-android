package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.PurchaseItem
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import java.time.Instant

/** purchases.csv: what each character bought and sold. */
object PurchasesFile {
    const val NAME = "purchases.csv"

    enum class Heading(override val heading: String) : Column {
        Character("Character"), Item("Item"), Price("Price"), Quantity("Quantity"), BoughtAfter("Bought After"),
        SoldAfter("Sold After"), Level("Level"), Rarity("Rarity"), AccessKind("Access Kind"), AccessID("Access ID"),
        AccessSource("Access Source"), AccessCharacter("Access Character"), ItemID("Item ID"),
        PurchaseID("Purchase ID"), Added("Added"), BoughtAfterID("Bought After ID"), SoldAfterID("Sold After ID")
    }

    val headings: List<String> = Heading.entries.map { it.heading }

    fun data(characters: List<CharacterRecord>): ByteArray = csvData(Heading.entries, characters.flatMap(::lines))

    fun rows(table: CSVTable, answers: FileAnswers = FileAnswers()): List<Row> {
        val numbers = listOf(Heading.Price, Heading.Quantity, Heading.Level)
        val parser = CellParser(table, numbers, listOf(Heading.BoughtAfter, Heading.SoldAfter), answers)
        return table.lines.map { Row(it.number, LineReader(it, parser)) }
    }

    private fun lines(character: CharacterRecord): List<Map<Heading, String>> {
        val places = PlaceWriter(character)
        return character.settings.wealth.purchases.values
            .sortedWith(compareBy({ it.addedAt }, { it.id }))
            .map { item(it, character) + places(it, places) + link(it.accessLink) }
    }

    private fun item(purchase: Purchase, character: CharacterRecord) = mapOf(
        Heading.Character to character.id,
        Heading.Item to purchase.name,
        Heading.Price to character.amountText(purchase.unitPrice),
        Heading.Quantity to "${purchase.quantity}",
        Heading.Level to "${purchase.level}",
        Heading.Rarity to purchase.rarity.name,
        Heading.ItemID to purchase.itemID,
        Heading.PurchaseID to purchase.id,
        Heading.Added to MomentText.text(purchase.addedAt)
    )

    private fun places(purchase: Purchase, places: PlaceWriter) = mapOf(
        Heading.BoughtAfter to places.text(purchase.boughtAfter),
        Heading.SoldAfter to purchase.soldAfter?.let(places::text).orEmpty(),
        Heading.BoughtAfterID to PlaceWriter.id(purchase.boughtAfter),
        Heading.SoldAfterID to purchase.soldAfter?.let(PlaceWriter::id).orEmpty()
    )

    private fun link(link: AccessLink?): Map<Heading, String> {
        if (link == null) return emptyMap()
        return mapOf(
            Heading.AccessKind to link.kind.rawValue,
            Heading.AccessID to link.sourceID,
            Heading.AccessSource to link.sourceName,
            Heading.AccessCharacter to link.characterName
        )
    }

    /** One purchase as the file has it. The row's number is the spreadsheet's. */
    class Row internal constructor(val number: Int, reader: LineReader) {
        val character: Cell<String> = reader.text(Heading.Character)
        val item: Cell<String> = reader.shortText(Heading.Item)

        /** The price of one. */
        val price: Cell<Amount> = reader.amount(Heading.Price)
        val quantity: Cell<Int> = reader.whole(Heading.Quantity, Purchase.QUANTITIES)
        val boughtAfter: Cell<LedgerPlace> = reader.place(Heading.BoughtAfter)
        val soldAfter: Cell<LedgerPlace> = reader.place(Heading.SoldAfter)
        val level: Cell<Int> = reader.whole(Heading.Level, Purchase.LEVELS)
        val rarity: Cell<Rarity> = reader.word(Heading.Rarity, Rarity.entries)

        /** An `AccessLink.Kind`'s raw value, or a word a newer version wrote, kept as it is. */
        val accessKind: Cell<String> = reader.shortText(Heading.AccessKind)
        val accessID: Cell<String> = reader.shortText(Heading.AccessID)
        val accessSource: Cell<String> = reader.shortText(Heading.AccessSource)
        val accessCharacter: Cell<String> = reader.shortText(Heading.AccessCharacter)
        val itemID: Cell<String> = reader.shortText(Heading.ItemID)
        val purchaseID: Cell<String> = reader.shortText(Heading.PurchaseID)
        val added: Cell<Instant> = reader.moment(Heading.Added)

        /** The session's key, or "start". */
        val boughtAfterID: Cell<String> = reader.shortText(Heading.BoughtAfterID)
        val soldAfterID: Cell<String> = reader.shortText(Heading.SoldAfterID)

        /** The cells that can't be taken as they are. */
        val troubles: List<CellTrouble>
            get() = handMadeTroubles() + listOfNotNull(
                added.trouble(Heading.Added),
                accessKind.trouble(Heading.AccessKind),
                accessID.trouble(Heading.AccessID),
                accessSource.trouble(Heading.AccessSource),
                accessCharacter.trouble(Heading.AccessCharacter),
                itemID.trouble(Heading.ItemID),
                purchaseID.trouble(Heading.PurchaseID),
                boughtAfterID.trouble(Heading.BoughtAfterID),
                soldAfterID.trouble(Heading.SoldAfterID)
            )

        /** Those of the columns a person fills in. */
        private fun handMadeTroubles() = listOfNotNull(
            item.trouble(Heading.Item),
            price.trouble(Heading.Price, FileAnswers.Question.DecimalMark),
            quantity.trouble(Heading.Quantity, FileAnswers.Question.DecimalMark),
            boughtAfter.trouble(Heading.BoughtAfter, FileAnswers.Question.DayOrder),
            soldAfter.trouble(Heading.SoldAfter, FileAnswers.Question.DayOrder),
            level.trouble(Heading.Level, FileAnswers.Question.DecimalMark),
            rarity.trouble(Heading.Rarity)
        )

        /**
         * The purchase as a row of our own backup has it. `existing` is the app's purchase with the same ID, whose
         * values stay where the file has no column for them. Null when the line has to wait: it has no ID, it lacks
         * what every purchase has, or something in it can't be read.
         */
        fun restored(existing: Purchase?, currency: Currency): Purchase? {
            val unitPrice = price.map { it.copper(currency) }
            if (troubles.isNotEmpty() || !unitPrice.isReadable) return null
            val purchase = (existing ?: newPurchase(unitPrice.value))?.takeIf { it.id == purchaseID.value }
            return purchase?.let { linked(placed(described(it, unitPrice.value))) }
        }

        /** What every purchase has is there, or there is none. */
        private fun newPurchase(unitPrice: Long?): Purchase? {
            val id = purchaseID.value ?: return null
            val name = item.value ?: return null
            val place = boughtAfterID.value
            if (unitPrice == null || place == null) return null
            val addedAt = added.value ?: Purchase.DISTANT_PAST
            return Purchase(id = id, name = name, unitPrice = unitPrice, addedAt = addedAt)
        }

        private fun described(purchase: Purchase, unitPrice: Long?): Purchase {
            val item = PurchaseItem(
                id = itemID.over(purchase.itemID).orEmpty(),
                name = item.value ?: purchase.name,
                level = level.over(purchase.level) ?: 0,
                rarity = rarity.over(purchase.rarity) ?: Rarity.Common
            )
            return purchase.described(item, unitPrice ?: purchase.unitPrice, quantity.over(purchase.quantity) ?: 1)
        }

        private fun placed(purchase: Purchase): Purchase = purchase
            .addedOn(added.value ?: purchase.addedAt)
            .movedTo(
                boughtAfter = boughtAfterID.value?.let(LedgerPlace::key) ?: purchase.boughtAfter,
                soldAfter = soldAfterID.map(LedgerPlace::key).over(purchase.soldAfter)
            )

        private fun linked(purchase: Purchase): Purchase {
            val link = accessKind.map { link(AccessLink.Kind(it), purchase.accessLink) }.over(purchase.accessLink)
            return if (link == null) purchase.unlinked() else purchase.linked(link)
        }

        /**
         * The link of this kind. The names of a missing column come from the link the app has, when that one names
         * the same source.
         */
        private fun link(kind: AccessLink.Kind, existing: AccessLink?): AccessLink {
            val sourceID = accessID.value ?: existing?.sourceID.orEmpty()
            val same = existing?.takeIf { it.kind == kind && it.sourceID == sourceID }
            return AccessLink(
                kind = kind,
                sourceID = sourceID,
                sourceName = accessSource.over(same?.sourceName).orEmpty(),
                characterName = accessCharacter.over(same?.characterName).orEmpty()
            )
        }
    }
}
