package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkIndex
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerGroup
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger

/**
 * What the ledger's rows share (`LedgerContext`): the character, the worked-out ledger and the rules. The Swift's
 * `change` is `LedgerScreen`'s, as a change goes through the store's lane.
 */
internal class LedgerContext(val record: CharacterRecord, val roster: CharacterRoster) {
    val ledger = WealthLedger(record)
    val rules = CampaignRules(record.campaign)

    /** Where each boon and Chronicle Sheet is used, on every character (R5.10). */
    val links = AccessLinkIndex(roster.characters)

    val currency: Currency
        get() = ledger.currency

    fun format(copper: Long): String = Money.format(copper, currency)

    fun figure(copper: Long) = Figure(format(copper), isNegative = copper < 0)

    /** What a line changed: "+5 sp" for money coming in, "−1 gp" for money going out. */
    fun changeFigure(copper: Long) = Figure(LedgerText.change(copper, currency), isNegative = copper < 0)

    /**
     * Where a purchase or sale can go: starting funds and every adventure, oldest first; with `from`, only from that
     * key on.
     */
    fun destinations(from: String? = null): List<Destination> = ledger.groups.filter { group ->
        group.place != LedgerGroup.Place.Unlisted && !group.isLocked &&
            (from == null || ledger.order.position(group.id) >= ledger.order.position(from))
    }.map { Destination(it.id, LedgerText.title(it)) }
}
