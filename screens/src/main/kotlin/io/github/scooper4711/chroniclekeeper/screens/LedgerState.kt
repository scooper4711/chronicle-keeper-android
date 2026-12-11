package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkIndex
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger
import io.github.scooper4711.chroniclekeeper.record.wealth.hasLedger

/** A figure as the ledger shows it: its text, and whether it is red for being below zero (`LedgerFigure`). */
data class Figure(val text: String, val isNegative: Boolean)

/** A place a purchase or a sale can go: starting funds or an adventure, by its key (`LedgerGroup.id`). */
data class Destination(val id: String, val title: String)

/** The notes under the section's title, which say what may be wrong with the balance (`LedgerNotes`). */
data class LedgerNotes(
    /** Said when the balance went below zero; null when it did not. */
    val overspent: String?,
    /** Said when adventures have no gold entered; null when none lack it. */
    val missingGold: String?
)

/**
 * The gold and purchases section (`WealthSection`): the balance on the title's line, the notes, the column titles and
 * each group of the ledger, worked out from the record the store has now.
 */
data class LedgerState(
    /** What the ledger counts in, which the money fields read and write. */
    val currency: Currency,
    /** The game whose items the purchase editor suggests (`ItemGame(campaign:)`); null where there is none. */
    val game: ItemGame?,
    val title: String,
    val balance: Figure,
    /** What a screen reader says of the balance: "Balance: 12 gp". */
    val balanceDescription: String,
    val notes: LedgerNotes,
    /** The titles over the columns: what it is, money coming in, bought and sold, the balance. */
    val columnTitles: List<String>,
    val groups: List<LedgerGroupState>
) {
    companion object {
        /** The section of a campaign without a ledger, which is never drawn. */
        val None = LedgerState(
            Currency.Gold, null, "", Figure("", false), "", LedgerNotes(null, null), emptyList(), emptyList()
        )

        /** The ledger of `record`, or `None` where its campaign has none. */
        fun ofCampaign(
            record: CharacterRecord,
            roster: CharacterRoster,
            links: AccessLinkIndex = AccessLinkIndex(roster.characters)
        ): LedgerState = if (CampaignRules(record.campaign).hasLedger) of(record, roster, links) else None

        /** The ledger of `record`, with the roster's other characters for the links between them. */
        fun of(
            record: CharacterRecord,
            roster: CharacterRoster,
            links: AccessLinkIndex = AccessLinkIndex(roster.characters)
        ): LedgerState {
            val context = LedgerContext(record, roster, links)
            val ledger = context.ledger
            val balance = context.figure(ledger.balance)
            return LedgerState(
                currency = ledger.currency,
                game = ItemGame.of(record.campaign),
                title = LedgerText.title(ledger.currency),
                balance = balance,
                balanceDescription = LedgerText.balanceDescription(balance.text),
                notes = notesOf(ledger),
                columnTitles = columnTitles(ledger.currency),
                groups = LedgerGroups.of(context)
            )
        }

        private fun notesOf(ledger: WealthLedger) = LedgerNotes(
            overspent = if (ledger.isOverspent) LedgerText.overspent(ledger.currency) else null,
            missingGold = if (ledger.adventuresWithoutGold > 0) {
                LedgerText.missingGold(ledger.adventuresWithoutGold, ledger.currency)
            } else {
                null
            }
        )

        private fun columnTitles(currency: Currency) = listOf(
            LedgerText.ADVENTURE_OR_ITEM, LedgerText.incomeTitle(currency), LedgerText.BOUGHT_AND_SOLD,
            LedgerText.BALANCE
        )
    }
}
