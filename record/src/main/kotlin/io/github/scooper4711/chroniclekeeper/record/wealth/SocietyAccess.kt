package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import java.util.Locale

/**
 * The uncommon and rare items every Pathfinder Society (second edition) character has Access to (R5.7): those whose
 * printed Access is membership in the Society, and those Paizo's Character Options page opens to all characters.
 * Buying one needs no boon, so its rarity isn't marked. Aeon stones are among them only as the Pathfinder Society
 * Guide prints them; the Core Rulebook's and GM Core's still need Access. The items are in `table`.
 */
object SocietyAccess {
    val table: List<SocietyAccessItem> = SocietyAccessTable.table

    val itemIDs: Set<String> = table.flatMap { it.ids }.toSet()

    val names: Set<String> = table.map { key(it.name) }.toSet()

    /**
     * Whether a character of this campaign may buy the purchase's item without a boon for its rarity. An item from
     * the item data is known by its ID; one typed by hand, by its name.
     */
    fun isOpen(purchase: Purchase, campaign: Campaign): Boolean {
        if (campaign != Campaign.Pathfinder2) return false
        if (purchase.itemID.isEmpty()) return key(purchase.name) in names
        return purchase.itemID in itemIDs
    }

    /** A name as it is compared: without case, curly apostrophes or doubled spaces. */
    internal fun key(name: String): String =
        name.lowercase(Locale.ROOT).replace("\u2019", "'").split(" ").filter { it.isNotEmpty() }.joinToString(" ")
}
