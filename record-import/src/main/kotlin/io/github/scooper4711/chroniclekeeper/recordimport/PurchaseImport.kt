package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerOrder
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.recordfiles.PurchasesFile.Heading
import java.time.Instant

/** What the lines of one file change. */
internal class ImportStep(
    val reports: List<LineReport>,
    val changes: List<CharacterChange>,
    val numbers: List<CountedNumbers> = emptyList()
)

/** Works out what the lines of one purchases.csv change. */
internal class PurchaseImport(
    private val record: ImportRecord,
    private val confirmed: Map<String, Map<Int, String>>,
    private val now: Instant
) {
    fun step(lines: List<PurchaseLine>): ImportStep {
        val sorted = CharacterSorter(record.roster.characters).sort(lines)
        val steps = sorted.byCharacter.map { (character, own) ->
            CharacterPurchases(character, confirmed[character.id].orEmpty()).step(own, record.items, now)
        }
        return ImportStep(
            reports = sorted.stopped + steps.flatMap { it.reports },
            changes = steps.flatMap { it.changes },
            numbers = steps.flatMap { it.numbers }
        )
    }
}

/** The same for one character. */
private class CharacterPurchases(
    private val character: CharacterRecord,
    /** The counted numbers the player said are right, with their sessions' keys. */
    private val confirmed: Map<Int, String>
) {
    private val reports = mutableListOf<LineReport>()
    private val purchases = character.settings.wealth.purchases
    private val places = PlaceFinder(character)

    fun step(lines: List<PurchaseLine>, items: ItemFinder, now: Instant): ImportStep {
        val game = ItemGame.of(character.campaign)
        if (game == null) {
            for (line in lines) report(line, LineOutcome.Refused(LineRefusal.NoLedger))
            return ImportStep(reports, emptyList())
        }
        val reader = PurchaseReader(character, game, items, places, now)
        val drafts = lines.mapNotNull { draft(it, reader) }
        val (waiting, settled) = drafts.partition { unconfirmed(it).isNotEmpty() }
        for (draft in waiting) report(draft, LineOutcome.Waits(WaitReason.CountedNumber))
        val change = change(settled, PurchaseMatcher(purchases, lines).match(settled))
        return ImportStep(reports, listOf(change).filterNot { it.isEmpty }, asked(waiting))
    }

    private fun draft(line: PurchaseLine, reader: PurchaseReader): PurchaseDraft? = try {
        reader.draft(line)
    } catch (stop: LineStop) {
        report(line, stop.outcome)
        null
    }

    private fun unconfirmed(draft: PurchaseDraft): List<Int> =
        draft.countedNumbers.filter { confirmed[it] != places.landingOfCounted(it)?.key }

    /** The numbers that lines wait for, which are asked about together. */
    private fun asked(waiting: List<PurchaseDraft>): List<CountedNumbers> {
        if (waiting.isEmpty()) return emptyList()
        val numbers = waiting.flatMap(::unconfirmed).distinct().sorted().mapNotNull { number ->
            places.landingOfCounted(number)?.let { CountedNumbers.Number(number, it) }
        }
        return listOf(CountedNumbers(character.id, numbers, waiting.size))
    }

    private fun change(drafts: List<PurchaseDraft>, results: Map<String, PurchaseMatcher.Result>): CharacterChange {
        val added = mutableListOf<Purchase>()
        val filled = mutableListOf<Purchase>()
        for (draft in drafts) {
            when (val result = results.getValue(draft.line.ownID)) {
                PurchaseMatcher.Result.New -> if (purchases.size + added.size < ImportLimits.PER_CHARACTER) {
                    added.add(draft.purchase)
                    report(draft, LineOutcome.Adds)
                } else {
                    report(draft, CharacterSorter.TOO_MANY)
                }
                is PurchaseMatcher.Result.Has -> fill(result.purchase, draft)?.let(filled::add)
                is PurchaseMatcher.Result.CameFromHere -> reportEarlier(result.purchase, draft)
                is PurchaseMatcher.Result.Shared ->
                    report(draft, LineOutcome.Waits(WaitReason.SamePurchaseTwice(result.purchase.name)))
                is PurchaseMatcher.Result.Elsewhere -> {
                    val place = places.landing(result.purchase.boughtAfter)
                    report(draft, LineOutcome.Waits(WaitReason.AtAnotherPlace(place)))
                }
            }
        }
        return CharacterChange(character.id, added = added, filled = filled)
    }

    /** The purchase came from this line with an earlier import. The time it was added then says nothing. */
    private fun reportEarlier(purchase: Purchase, draft: PurchaseDraft) {
        val isUnchanged = purchase == draft.purchase.addedOn(purchase.addedAt)
        val notes = if (isUnchanged) emptyList() else listOf(LineNote.ChangedSince)
        report(draft.copy(notes = notes), LineOutcome.IsThere)
    }

    /** The purchase the app has with the sale and the access it lacks; null when the line brings neither. */
    private fun fill(purchase: Purchase, draft: PurchaseDraft): Purchase? {
        val fill = PurchaseFill(purchase, draft, places.order)
        // What the line would have brought as a new purchase doesn't matter.
        val notes = draft.notes.filter { it is LineNote.UnknownID } + fill.kept.map { LineNote.Keeps(it.heading) }
        val outcome =
            if (fill.filled.isEmpty()) LineOutcome.IsThere else LineOutcome.Fills(fill.filled.map { it.heading })
        report(draft.copy(notes = notes), outcome)
        return fill.purchase.takeIf { fill.filled.isNotEmpty() }
    }

    private fun report(draft: PurchaseDraft, outcome: LineOutcome) {
        val report = draft.line.report(outcome).copy(character = character.id, notes = draft.notes)
        reports.add(report.copy(boughtAfter = draft.boughtAfter, soldAfter = draft.soldAfter))
    }

    private fun report(line: PurchaseLine, outcome: LineOutcome) {
        reports.add(line.report(outcome).copy(character = character.id))
    }
}

/** What a line adds to a purchase the app has, and where the two say something else. */
private class PurchaseFill(private val existing: Purchase, private val draft: PurchaseDraft, order: LedgerOrder) {
    private val line = draft.purchase
    private val newSale = line.soldAfter?.takeIf { it != existing.soldAfter }
    private val takesSale = newSale != null && existing.soldAfter == null &&
        order.position(newSale) >= order.position(existing.boughtAfter)
    private val newLink = line.accessLink.takeIf { existing.accessLink == null }

    /** The purchase with what it lacked. */
    val purchase: Purchase = existing
        .let { if (newSale != null && takesSale) it.soldAt(newSale) else it }
        .let { if (newLink != null) it.linked(newLink) else it }

    val filled: List<Heading> =
        listOfNotNull(Heading.SoldAfter.takeIf { takesSale }, Heading.AccessID.takeIf { newLink != null })

    /** The app's value stays. */
    val kept: List<Heading> =
        listOfNotNull(Heading.SoldAfter.takeIf { newSale != null && !takesSale }) + differences()

    /** An empty cell says nothing. */
    private fun differences(): List<Heading> {
        val row = draft.line.row
        return listOfNotNull(
            Heading.Item.takeIf { PlainText.ofItem(line.name) != PlainText.ofItem(existing.name) },
            Heading.Price.takeIf { row.price.value != null && line.unitPrice != existing.unitPrice },
            Heading.Quantity.takeIf { row.quantity.value != null && line.quantity != existing.quantity },
            Heading.BoughtAfter.takeIf { row.boughtAfter.value != null && line.boughtAfter != existing.boughtAfter },
            Heading.Level.takeIf { row.level.value != null && line.level != existing.level },
            Heading.Rarity.takeIf { row.rarity.value != null && line.rarity != existing.rarity }
        )
    }
}
