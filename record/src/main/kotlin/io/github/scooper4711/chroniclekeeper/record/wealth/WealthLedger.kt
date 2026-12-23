package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import java.util.Locale

/** One line of the ledger, with the balance after it. */
data class LedgerLine(
    val entry: Entry,
    /** The balance after this line, in copper. */
    val balance: Long
) {
    sealed interface Entry {
        data class StartingFunds(val amount: Long) : Entry

        /** The gold an adventure gave, or null when the field is empty (counted as nothing). */
        data class Earned(val amount: Long?) : Entry

        /**
         * The gold entered for a second copy of a Chronicle the character already earned (R2.12, R5.12): shown, but
         * not counted.
         */
        data class NotCounted(val amount: Long?) : Entry

        /** Income earned after the adventure and not on its sheet (R5.14), or null when the field is empty. */
        data class EarnedIncome(val amount: Long?) : Entry

        data class PurchaseMade(val purchase: Purchase, val marks: List<LegalityMark>) : Entry

        data class Sale(val purchase: Purchase) : Entry
    }

    val id: String
        get() = when (entry) {
            is Entry.StartingFunds -> "start"
            is Entry.Earned, is Entry.NotCounted -> "earned"
            is Entry.EarnedIncome -> "earnedIncome"
            is Entry.PurchaseMade -> "purchase-${entry.purchase.id}"
            is Entry.Sale -> "sale-${entry.purchase.id}"
        }

    /** What this line adds to the balance (negative for a purchase). */
    val amount: Long
        get() = when (entry) {
            is Entry.StartingFunds -> entry.amount
            is Entry.Earned -> entry.amount ?: 0
            is Entry.NotCounted -> 0
            is Entry.EarnedIncome -> entry.amount ?: 0
            is Entry.PurchaseMade -> -entry.purchase.cost
            is Entry.Sale -> entry.purchase.saleValue
        }
}

/** A run of lines: starting gold, one adventure, or the purchases whose adventure paizo.com no longer lists. */
data class LedgerGroup(
    val place: Place,
    val lines: List<LedgerLine>,
    /** The character's level after this group's credit, which purchases in it are checked against. */
    val characterLevel: Int
) {
    sealed interface Place {
        data object Start : Place

        data class Session(val progress: SessionProgress) : Place

        data object Unlisted : Place
    }

    /** The key purchases in this group carry in `boughtAfter` and `soldAfter`. */
    val id: String
        get() = when (place) {
            Place.Start -> ""
            is Place.Session -> place.progress.session.keyWithinCharacter
            Place.Unlisted -> "unlisted"
        }

    /**
     * What a folded group still says (R5.13): "2 purchases, 1 sale", a middle dot and the balance after it
     * ("120 gp"). The locale defaults to the device's format locale, as Apple's `autoupdatingCurrent` does.
     */
    fun foldedSummary(currency: Currency, locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): String {
        val counts = listOfNotNull(count(purchaseCount, "purchase"), count(saleCount, "sale"))
        val balance = Money.format(lines.lastOrNull()?.balance ?: 0, currency, locale)
        return (if (counts.isEmpty()) listOf("Nothing bought or sold") else counts).joinToString(", ") +
            " \u00B7 $balance"
    }

    /**
     * Whether the group is a repeat no Replay covers (R5.12): nothing can be added, bought, sold or moved into it,
     * and its gold can't be typed. What is in it already can still be moved out or removed.
     */
    val isLocked: Boolean
        get() = place is Place.Session && !place.progress.counts

    /** The name a group's folding is remembered by: its key, or "start" for starting gold, whose key is empty. */
    val foldingKey: String
        get() = id.ifEmpty { "start" }

    private val purchaseCount: Int
        get() = lines.count { it.entry is LedgerLine.Entry.PurchaseMade }

    private val saleCount: Int
        get() = lines.count { it.entry is LedgerLine.Entry.Sale }

    private fun count(number: Int, noun: String): String? =
        if (number == 0) null else "$number $noun${if (number == 1) "" else "s"}"
}

/**
 * A character's ledger worked out from their record (R5.6): starting funds, then for each adventure, oldest first
 * in the order credit was banked, the gold it gave, the income earned after it, the sales and then the purchases
 * made after it.
 */
class WealthLedger(record: CharacterRecord) {
    val currency: Currency
    val groups: List<LedgerGroup>

    /** The order of the groups' keys, for moving purchases and sales. */
    val order: LedgerOrder

    /** How many adventures have no gold entered, so the balance is incomplete (R5.2). */
    val adventuresWithoutGold: Int

    /** The balance after the last line. */
    val balance: Long
        get() = groups.lastOrNull()?.lines?.lastOrNull()?.balance ?: 0

    /** Whether the balance went below zero anywhere (R5.6). */
    val isOverspent: Boolean
        get() = groups.any { group -> group.lines.any { it.balance < 0 } }

    init {
        val rules = CampaignRules(record.campaign)
        val places = places(record)
        val wealth = record.settings.wealth
        val builder = LedgerGroupBuilder(wealth, rules, record)
        var runningBalance = 0L
        val built = places.map { place ->
            builder.group(place, runningBalance).also { group ->
                // The Swift passes the balance `inout`: after a group it is the balance of the group's last line.
                runningBalance = group.lines.lastOrNull()?.balance ?: runningBalance
            }
        }
        groups = built.filter { group -> group.place != LedgerGroup.Place.Unlisted || group.lines.isNotEmpty() }
        currency = rules.currency
        order = LedgerOrder(
            places.mapNotNull { sessionKey(it) },
            locked = groups.filter { it.isLocked }.map { it.id }.toSet()
        )
        adventuresWithoutGold = record.sessions.count {
            it.counts && wealth.earned[it.session.keyWithinCharacter] == null
        }
    }

    private fun places(record: CharacterRecord): List<LedgerGroup.Place> {
        // Swift's `sorted` isn't documented as stable and Kotlin's is; `applyOrder` is unique per session.
        val sessions = record.sessions.sortedBy { it.applyOrder }
        return listOf<LedgerGroup.Place>(LedgerGroup.Place.Start) + sessions.map { LedgerGroup.Place.Session(it) } +
            LedgerGroup.Place.Unlisted
    }

    private fun sessionKey(place: LedgerGroup.Place): String? =
        if (place is LedgerGroup.Place.Session) place.progress.session.keyWithinCharacter else null
}

/** Builds each group's lines from the running balance. */
private class LedgerGroupBuilder(
    private val wealth: CharacterWealth,
    private val rules: CampaignRules,
    private val record: CharacterRecord
) {
    private val knownKeys: Set<String> = record.sessions.map { it.session.keyWithinCharacter }.toSet() + ""

    /** The group for a place, whose first line starts from `startBalance`. */
    fun group(place: LedgerGroup.Place, startBalance: Long): LedgerGroup {
        val level = characterLevel(place)
        // Sales come before purchases, so selling to buy doesn't dip below zero; but an item bought and sold after
        // the same adventure is listed as bought first.
        val sales = purchases(place) { it.soldAfter }
        val isBoughtHere = { purchase: Purchase -> purchase.boughtAfter == purchase.soldAfter }
        val entries = mutableListOf<LedgerLine.Entry>()
        opening(place)?.let { entries.add(it) }
        earnedIncome(place)?.let { entries.add(it) }
        entries += sales.filterNot(isBoughtHere).map { LedgerLine.Entry.Sale(it) }
        entries += purchases(place) { it.boughtAfter }.map {
            LedgerLine.Entry.PurchaseMade(it, PurchaseLegality.marks(it, level, record.campaign))
        }
        entries += sales.filter(isBoughtHere).map { LedgerLine.Entry.Sale(it) }
        var balance = startBalance
        val lines = entries.map { entry ->
            LedgerLine(entry, balance + LedgerLine(entry, 0).amount).also { balance = it.balance }
        }
        return LedgerGroup(place, lines, level)
    }

    private fun opening(place: LedgerGroup.Place): LedgerLine.Entry? = when (place) {
        LedgerGroup.Place.Start ->
            LedgerLine.Entry.StartingFunds(
                wealth.startingFunds ?: rules.startingFunds(record.settings.startingLevel)
            )
        is LedgerGroup.Place.Session -> earned(place.progress)
        LedgerGroup.Place.Unlisted -> null
    }

    /**
     * The income earned after an adventure that counts (R5.14): none for the start, the unlisted purchases or a
     * duplicate credit, whose gold doesn't count either.
     */
    private fun earnedIncome(place: LedgerGroup.Place): LedgerLine.Entry? {
        if (place !is LedgerGroup.Place.Session || !place.progress.counts) return null
        return LedgerLine.Entry.EarnedIncome(wealth.earnedIncome[place.progress.session.keyWithinCharacter])
    }

    /** The gold the adventure gave, which a duplicate credit's doesn't count (R5.12). */
    private fun earned(progress: SessionProgress): LedgerLine.Entry {
        val amount = wealth.earned[progress.session.keyWithinCharacter]
        return if (progress.counts) LedgerLine.Entry.Earned(amount) else LedgerLine.Entry.NotCounted(amount)
    }

    /**
     * The purchases whose key (`boughtAfter` or `soldAfter`) puts them in this group, in the order added: by
     * `addedAt`, then by ID (Swift's tuple comparison; its String order is by Unicode scalar, Kotlin's by UTF-16
     * unit, which differ only for IDs with characters outside the Basic Multilingual Plane).
     */
    private fun purchases(place: LedgerGroup.Place, keyedBy: (Purchase) -> String?): List<Purchase> =
        wealth.purchases.values.filter { purchase ->
            val value = keyedBy(purchase)
            when {
                value == null -> false
                place == LedgerGroup.Place.Start -> value.isEmpty()
                place is LedgerGroup.Place.Session -> value == place.progress.session.keyWithinCharacter
                else -> value !in knownKeys
            }
        }.sortedWith(compareBy({ it.addedAt }, { it.id }))

    private fun characterLevel(place: LedgerGroup.Place): Int = when (place) {
        LedgerGroup.Place.Start -> rules.startingLevel(record.settings.startingLevel)
        is LedgerGroup.Place.Session ->
            ProgressCalculator(record.campaign)
                .level(place.progress.totalXP, record.settings.startingLevel).level
        LedgerGroup.Place.Unlisted -> record.level.level
    }
}
