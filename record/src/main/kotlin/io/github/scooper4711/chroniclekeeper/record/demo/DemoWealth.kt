package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import io.github.scooper4711.chroniclekeeper.record.wealth.setCreditTiming
import java.time.Instant
import java.util.Locale

/**
 * Made-up ledgers for the demo characters (R5): gold entered for some adventures and left empty for others, a
 * purchase above the character's level, one sold and one linked to a boon, and the gold of a session paizo.com
 * doesn't list yet, so every kind of ledger line shows.
 */
object DemoWealth {
    /** The demo characters' settings, holding their ledgers. */
    val settings: Map<String, CharacterSettings>
        get() = mapOf(
            "${DemoAccount.PLAYER_NUMBER}-2001" to settingsWith(valeria()),
            "${DemoAccount.PLAYER_NUMBER}-2002" to settingsWith(pip()),
            "${DemoAccount.PLAYER_NUMBER}-2003" to settingsWith(morrow()),
            "${DemoAccount.PLAYER_NUMBER}-701" to settingsWith(zix())
        )

    /** Her GM credit (`DemoAccount.morrowSessions`) applied at once, as the player chose (R2.13). */
    private fun morrow(): CharacterWealth = CharacterWealth().setCreditTiming(CreditTiming.AtOnce, "90013#13")

    /**
     * Gold for her first four adventures, and for the newest from its chronicle sheet; a Healing Potion (Lesser)
     * (level 3) bought at level 1 is marked, and her leather armor is sold once she buys chain mail.
     */
    private fun valeria(): CharacterWealth {
        val gold = Money.COPPER_PER_GOLD
        val potions = item("Healing Potion (Minor)", level = 1, price = 4 * gold, after = "").withQuantity(2)
        val armor = item("Leather Armor", level = 0, price = 2 * gold, after = "").soldAt("9004#4")
        val wealth = ledger(
            earned = mapOf(
                "9001#1" to 14 * gold, "9002#2" to 20 * gold, "9003#3" to 7 * gold, "9004#4" to 38 * gold,
                DemoChronicles.SESSION_KEY to (DemoChronicles.reading.funds ?: 0L)
            ),
            purchases = listOf(
                item("Longsword", level = 0, price = 1 * gold, after = ""), armor, potions,
                item("Healing Potion (Lesser)", level = 3, price = 12 * gold, after = "9001#1"),
                item("Chain Mail", level = 1, price = 6 * gold, after = "9004#4")
            )
        )
        return wealth.withReading(DemoChronicles.SESSION_KEY, DemoChronicles.reading)
    }

    /** Only the chronicle sheet of a session paizo.com doesn't list yet, with its gold (R1.14). */
    private fun pip(): CharacterWealth {
        val wealth = CharacterWealth(
            earned = mapOf(DemoChronicles.unreportedKey to (DemoChronicles.unreportedReading.funds ?: 0L))
        )
        return wealth.withReading(DemoChronicles.unreportedKey, DemoChronicles.unreportedReading)
    }

    /**
     * Credits for his first adventure; an uncommon item that his boon gives Access to, so it has a check (R5.10).
     */
    private fun zix(): CharacterWealth {
        val credit = Money.COPPER_PER_CREDIT
        val medpatches = item("Medpatch", level = 0, price = 5 * credit, after = "").withQuantity(3)
        val beacon = DemoBoons.boons.firstOrNull { it.name == "Drift Beacon" }
        val drone = item("Holo-Skin Drone", level = 1, price = 120 * credit, after = "9009#9")
            .withRarity(Rarity.Uncommon)
            .let { purchase -> beacon?.let { purchase.linked(AccessLink(it)) } ?: purchase }
        return ledger(
            earned = mapOf("9009#9" to 140 * credit),
            purchases = listOf(item("Laser Pistol", level = 0, price = 50 * credit, after = ""), medpatches, drone)
        )
    }

    private fun settingsWith(wealth: CharacterWealth): CharacterSettings = CharacterSettings(wealth = wealth)

    /** A ledger whose purchases were added in the order given, a second apart. */
    private fun ledger(earned: Map<String, Long>, purchases: List<Purchase>): CharacterWealth {
        var wealth = CharacterWealth(earned = earned)
        purchases.forEachIndexed { index, purchase ->
            val added = purchase.addedOn(Instant.ofEpochSecond(DemoAccount.READ_AT_SECONDS + index))
            wealth = wealth.add(added)
        }
        return wealth
    }

    /**
     * A purchase of the demo's item, which has its catalog ID when the item data has it. The date is set later by
     * `ledger`, so the purchase starts with the Apple app's distant past.
     */
    private fun item(name: String, level: Int, price: Long, after: String): Purchase = Purchase(
        id = "demo-${name.lowercase(Locale.ROOT).filter { it.isLetter() }}",
        itemID = catalogIDs[name] ?: "",
        name = name,
        level = level,
        unitPrice = price,
        boughtAfter = after,
        addedAt = Purchase.DISTANT_PAST
    )

    /** The item data's ids of the demo's items, so they show their icons as a real purchase does. */
    private val catalogIDs = mapOf(
        "Longsword" to "pf2e/LJdbVTOZog39EEbi", "Leather Armor" to "pf2e/4tIVTg9wj56RrveA",
        "Chain Mail" to "pf2e/Kf4eJEXnFPuAsseP", "Healing Potion (Minor)" to "pf2e/2RuepCemJhrpKKao",
        "Healing Potion (Lesser)" to "pf2e/e0vSAQfxhHauiAoD", "Laser Pistol" to "sf2e/qIgcUV22LaDCzmb2"
    )
}

/** This ledger with the sheet's reading filed under its session's key, as the app keeps a sheet's reading. */
private fun CharacterWealth.withReading(key: String, reading: SheetReading): CharacterWealth =
    copy(sheetReadings = sheetReadings + (key to reading))
