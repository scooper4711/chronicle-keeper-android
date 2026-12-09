package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign

/**
 * Why a purchase may not be Society legal where it sits in the ledger (R5.7). Only level and rarity are checked.
 * The user says what gives Access by linking the purchase to a boon or a Chronicle Sheet (`AccessLink`, R5.10);
 * the limited and restricted lists come later.
 */
sealed interface LegalityMark {
    /** The item's level is above what the character could buy at that point. */
    data class AboveLevel(val itemLevel: Int, val limit: Int) : LegalityMark

    /** The item isn't common, so it needs Access. */
    data class NotCommon(val rarity: Rarity) : LegalityMark

    /** The reason in words, for help text and VoiceOver. */
    val explanation: String
        get() = when (this) {
            is AboveLevel -> "Level $itemLevel: above the highest item level the character could buy here ($limit)."
            is NotCommon -> "${capitalized(rarity)}: needs Access, such as from a boon or a Chronicle Sheet."
        }

    /** The reason as it reads once the user has linked the purchase to what allows it. */
    fun explanation(coveredBy: AccessLink): String = when (this) {
        is AboveLevel -> "Level $itemLevel: above the highest item level the character could buy here ($limit), " +
            "allowed by ${coveredBy.sourceDescription}."
        is NotCommon -> "${capitalized(rarity)}: Access from ${coveredBy.sourceDescription}."
    }
}

// The Swift's `rarity.rawValue.capitalized`; the Kotlin enum's names are the capitalized raw values.
private fun capitalized(rarity: Rarity): String = rarity.name

/**
 * The Purchasing Guidelines of the Guide to Organized Play: a character may buy common items (or items they have
 * Access to) "of item level equal to or lower than their character level", where a character below 2nd level
 * counts as 2nd.
 */
object PurchaseLegality {
    const val MINIMUM_ITEM_LEVEL_LIMIT = 2

    /** The highest item level a character of this level may buy. */
    fun itemLevelLimit(characterLevel: Int): Int = maxOf(characterLevel, MINIMUM_ITEM_LEVEL_LIMIT)

    /**
     * The marks on a purchase made by a character of this level in this campaign; empty when nothing is wrong. The
     * campaign says which items every character has Access to (`SocietyAccess`), whose rarity isn't marked.
     */
    fun marks(purchase: Purchase, characterLevel: Int, campaign: Campaign): List<LegalityMark> {
        val marks = mutableListOf<LegalityMark>()
        val limit = itemLevelLimit(characterLevel)
        if (purchase.level > limit) marks.add(LegalityMark.AboveLevel(purchase.level, limit))
        if (purchase.rarity != Rarity.Common && !SocietyAccess.isOpen(purchase, campaign)) {
            marks.add(LegalityMark.NotCommon(purchase.rarity))
        }
        return marks
    }

    /** Why a marked purchase has its warning, in a sentence each. */
    fun warning(marks: List<LegalityMark>): String =
        (listOf("This purchase may not be Society legal.") + marks.map { it.explanation }).joinToString(" ")

    /**
     * What a linked purchase's check says: each mark the link waives, or only the link when nothing is marked
     * (the purchase was moved or edited since).
     */
    fun explanation(marks: List<LegalityMark>, coveredBy: AccessLink): String {
        if (marks.isEmpty()) return "Linked to ${coveredBy.sourceDescription}."
        return marks.joinToString(" ") { it.explanation(coveredBy) }
    }
}
