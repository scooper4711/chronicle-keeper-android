package io.github.scooper4711.chroniclekeeper.ui

/** The section's id, which keeps whether it is folded, and its tags, as the tests find them. */
const val LEDGER_SECTION = "wealth"

/** The tag of the balance on the section's title line. */
const val LEDGER_BALANCE = "ledger.balance"

/** The tag of the note about a balance below zero, and of the one about adventures without gold. */
const val LEDGER_OVERSPENT = "ledger.overspent"
const val LEDGER_MISSING_GOLD = "ledger.missing-gold"

/** The tag of a group's title, which folds it: `ledger.group.<folding key>`. */
fun ledgerGroupTag(foldingKey: String): String = "ledger.group.$foldingKey"

/** The tag of a group's "Add Purchase": `ledger.add.<folding key>`. */
fun ledgerAddTag(foldingKey: String): String = "ledger.add.$foldingKey"

/** The tag of a line, `ledger.row.<folding key>.<line ID>`. */
fun ledgerRowTag(foldingKey: String, lineId: String): String = "ledger.row.$foldingKey.$lineId"

/** The tag of a line's menu button, `ledger.menu.<purchase ID>`. */
fun ledgerMenuTag(purchaseId: String): String = "ledger.menu.$purchaseId"

/** The tag of one choice of a menu, `ledger.menu.<purchase ID>.<choice>`. */
fun ledgerChoiceTag(purchaseId: String, choice: String): String = "ledger.menu.$purchaseId.$choice"

/** The tag of a purchase's sign, `ledger.sign.<purchase ID>`. */
fun ledgerSignTag(purchaseId: String): String = "ledger.sign.$purchaseId"
