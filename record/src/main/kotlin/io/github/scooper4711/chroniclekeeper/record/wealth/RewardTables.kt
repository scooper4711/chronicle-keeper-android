package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules

/**
 * Whether characters of this campaign keep a ledger of gold and purchases (R5). First edition campaigns
 * don't: the app has no item data for them and their economy is different.
 */
val CampaignRules.hasLedger: Boolean
    get() = campaign == Campaign.Pathfinder2 || campaign == Campaign.Starfinder2

val CampaignRules.currency: Currency
    get() = if (campaign == Campaign.Starfinder2) Currency.Credits else Currency.Gold

/**
 * The starting funds of a new character, in copper: the lump-sum option for its starting level. Guide to
 * Organized Play: Pathfinder Society, Character Creation ("15 gp"; 75, 270 and 720 gp at 3rd, 5th and 7th);
 * Starfinder Society Guide, Character Creation, "Credits-Only Option" (150, 750, 2,700 and 7,200 cr).
 */
fun CampaignRules.startingFunds(level: Int): Long {
    val table = if (campaign == Campaign.Starfinder2) starfinderStartingCredits else pathfinderStartingGold
    val unit = if (campaign == Campaign.Starfinder2) Money.COPPER_PER_CREDIT else Money.COPPER_PER_GOLD
    // `startingLevel` gives only the levels both tables have.
    return table.getValue(startingLevel(level)) * unit
}

/**
 * The amount shown as a placeholder in an adventure's gold field, in copper, for a character of this level;
 * null where the table has none. Pathfinder: 10 Treasure Bundles, the most an adventure gives (Guide,
 * "Treasure Bundles", the "10 TB" column). Starfinder: the Credits Awarded table (Starfinder Society Guide,
 * GM Basics), levels 1 to 10. Only a hint: the chronicle says what was really earned.
 */
fun CampaignRules.fundsHint(level: Int): Long? = when (campaign) {
    Campaign.Pathfinder2 -> tenTreasureBundlesInSilver[level]?.times(Money.COPPER_PER_SILVER)
    Campaign.Starfinder2 -> creditsAwarded[level]?.times(Money.COPPER_PER_CREDIT)
    else -> null
}

private val pathfinderStartingGold: Map<Int, Long> = mapOf(1 to 15L, 3 to 75L, 5 to 270L, 7 to 720L)
private val starfinderStartingCredits: Map<Int, Long> = mapOf(1 to 150L, 3 to 750L, 5 to 2_700L, 7 to 7_200L)

/** 10 Treasure Bundles by level, in silver pieces (14 gp at 1st level up to 36,800 gp at 20th). */
private val tenTreasureBundlesInSilver: Map<Int, Long> = mapOf(
    1 to 140L, 2 to 220L, 3 to 380L, 4 to 640L, 5 to 1_000L, 6 to 1_500L, 7 to 2_200L, 8 to 3_000L, 9 to 4_400L,
    10 to 6_000L, 11 to 8_600L, 12 to 12_400L, 13 to 18_800L, 14 to 27_400L, 15 to 40_800L, 16 to 62_000L,
    17 to 96_000L, 18 to 156_000L, 19 to 266_000L, 20 to 368_000L,
)

private val creditsAwarded: Map<Int, Long> = mapOf(
    1 to 140L, 2 to 220L, 3 to 380L, 4 to 640L, 5 to 1_000L, 6 to 1_500L, 7 to 2_200L, 8 to 3_000L, 9 to 4_400L,
    10 to 6_000L,
)
