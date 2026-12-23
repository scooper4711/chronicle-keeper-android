package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateText
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetChecker
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkUse
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerGroup
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerLine
import io.github.scooper4711.chroniclekeeper.record.wealth.LegalityMark
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.PurchaseLegality
import io.github.scooper4711.chroniclekeeper.record.wealth.fundsHint
import io.github.scooper4711.chroniclekeeper.record.wealth.startingFunds

/** Builds a ledger line's state (`OpeningLine`, `EarnedIncomeLine`, `PurchaseLine`, `SaleLine`). */
internal object LedgerRows {
    fun of(line: LedgerLine, group: LedgerGroup, context: LedgerContext): LedgerRowState =
        when (val entry = line.entry) {
            is LedgerLine.Entry.StartingFunds, is LedgerLine.Entry.Earned, is LedgerLine.Entry.NotCounted ->
                opening(line, group, context)
            is LedgerLine.Entry.EarnedIncome -> income(line, group, context)
            is LedgerLine.Entry.PurchaseMade -> purchase(line, entry, group, context)
            is LedgerLine.Entry.Sale -> sale(line, entry.purchase, context)
        }

    private fun opening(line: LedgerLine, group: LedgerGroup, context: LedgerContext): OpeningRow {
        val place = group.place
        val progress = (place as? LedgerGroup.Place.Session)?.progress
        return OpeningRow(
            id = line.id,
            balance = context.figure(line.balance),
            label = LedgerText.openingLabel(place == LedgerGroup.Place.Start, context.currency),
            field = field(group, context),
            sessionKey = progress?.session?.keyWithinCharacter.orEmpty(),
            fundsNote = if (progress == null) FundsNote.None else fundsNote(group.id, context),
            duplicateNote = if (progress != null && !progress.counts) DuplicateText.GOLD_NOTE else null
        )
    }

    /** The line under an adventure's gold for income earned after it and not on its sheet (R5.14). */
    private fun income(line: LedgerLine, group: LedgerGroup, context: LedgerContext): OpeningRow {
        val field = MoneyFieldState(
            LedgerText.incomeLabel(LedgerText.title(group)), context.record.settings.wealth.earnedIncome[group.id],
            LedgerText.OFF_SHEET, MoneyTarget.EarnedIncome(group.id), isEnabled = true
        )
        return OpeningRow(
            id = line.id, balance = context.figure(line.balance), label = LedgerText.INCOME_EARNED, field = field,
            sessionKey = group.id, fundsNote = FundsNote.None, duplicateNote = null
        )
    }

    private fun field(group: LedgerGroup, context: LedgerContext): MoneyFieldState? {
        val wealth = context.record.settings.wealth
        return when (val place = group.place) {
            LedgerGroup.Place.Start -> {
                val campaignAmount = context.rules.startingFunds(context.record.settings.startingLevel)
                MoneyFieldState(
                    LedgerText.STARTING_FUNDS_LABEL, wealth.startingFunds, context.format(campaignAmount),
                    MoneyTarget.StartingFunds, isEnabled = true
                )
            }
            is LedgerGroup.Place.Session -> MoneyFieldState(
                LedgerText.earnedLabel(LedgerText.title(group)), wealth.earned[group.id], hint(place, context),
                MoneyTarget.Earned(group.id), isEnabled = !group.isLocked
            )
            LedgerGroup.Place.Unlisted -> null
        }
    }

    /** The most the adventure could have given at the level it was played, only as a hint (R5.2). */
    private fun hint(place: LedgerGroup.Place.Session, context: LedgerContext): String =
        context.rules.fundsHint(place.progress.goldLevel)?.let { LedgerText.upTo(context.format(it)) }
            ?: LedgerText.FROM_THE_CHRONICLE

    /** A mark when the amount is the chronicle sheet's, or the warning when the sheet gives another. */
    private fun fundsNote(key: String, context: LedgerContext): FundsNote {
        val record = context.record
        val funds = record.settings.wealth.sheetReadings[key]?.funds ?: return FundsNote.None
        if (record.settings.wealth.earned[key] == funds) return FundsNote.FromSheet
        val session = record.sessions.firstOrNull { it.session.keyWithinCharacter == key }?.session
            ?: return FundsNote.None
        val warning = SheetChecker(record, context.roster).warnings(session)
            .firstOrNull { it.kind == SheetMismatch.Kind.Funds } ?: return FundsNote.None
        return FundsNote.Warning(warning.id, warning.message)
    }

    private fun purchase(
        line: LedgerLine,
        entry: LedgerLine.Entry.PurchaseMade,
        group: LedgerGroup,
        context: LedgerContext
    ): PurchaseRow {
        val purchase = entry.purchase
        val link = purchase.accessLink?.takeIf { context.links.isCounted(it) }
        val marks = entry.marks
        return PurchaseRow(
            id = line.id,
            balance = context.figure(line.balance),
            purchase = purchase,
            purchaseId = purchase.id,
            itemId = purchase.itemID,
            name = LedgerText.withQuantity(purchase.name, purchase.quantity),
            spokenName = LedgerText.spokenName(purchase.name, purchase.quantity),
            levelText = LedgerText.level(purchase.level),
            isWarned = link == null && marks.isNotEmpty(),
            sign = sign(marks, link),
            conflictNote = conflictNote(purchase, context),
            uncountedNote = purchase.accessLink?.takeIf { !context.links.isCounted(it) }
                ?.let { DuplicateText.uncountedLink(it) },
            change = context.changeFigure(line.amount),
            actionsLabel = LedgerText.actionsFor(purchase.name),
            isLocked = group.isLocked,
            menu = purchaseMenu(entry, link, group, context)
        )
    }

    /** A check for a linked purchase, whatever its marks; otherwise a warning for a marked one. */
    private fun sign(marks: List<LegalityMark>, link: AccessLink?): LegalitySign = when {
        link != null -> LegalitySign.Check(link.linkedLabel, PurchaseLegality.explanation(marks, link))
        marks.isNotEmpty() -> LegalitySign.Warning(
            LedgerText.NOT_LEGAL, marks.joinToString(" ") { it.explanation }, PurchaseLegality.warning(marks)
        )
        else -> LegalitySign.None
    }

    private fun conflictNote(purchase: Purchase, context: LedgerContext): String? {
        val record = context.record
        val note = context.links.conflictNote(AccessLinkUse(record.id, record.name, purchase))
        return note.ifEmpty { null }
    }

    /** In a locked group (a repeat no Replay covers, R5.12) a purchase can only be moved out or removed. */
    private fun purchaseMenu(
        entry: LedgerLine.Entry.PurchaseMade,
        coveringLink: AccessLink?,
        group: LedgerGroup,
        context: LedgerContext
    ): List<MenuItem> = buildList {
        val purchase = entry.purchase
        if (!group.isLocked) {
            add(MenuItem.Edit)
            purchase.accessLink?.let { add(MenuItem.Unlink(it.unlinkTitle)) }
            if (coveringLink == null && entry.marks.isNotEmpty()) add(MenuItem.Link)
            if (!purchase.isSold) add(MenuItem.SellAfter(context.destinations(purchase.boughtAfter)))
        }
        add(MenuItem.MoveTo(context.destinations()))
        add(MenuItem.Remove)
    }

    private fun sale(line: LedgerLine, purchase: Purchase, context: LedgerContext) = SaleRow(
        id = line.id,
        balance = context.figure(line.balance),
        purchaseId = purchase.id,
        itemId = purchase.itemID,
        name = LedgerText.sold(purchase.name, purchase.quantity),
        change = context.changeFigure(line.amount),
        actionsLabel = LedgerText.actionsForSale(purchase.name),
        menu = listOf(MenuItem.MoveSaleTo(context.destinations(purchase.boughtAfter)), MenuItem.UndoSale)
    )
}
