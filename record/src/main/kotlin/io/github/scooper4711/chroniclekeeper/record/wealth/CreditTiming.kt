package io.github.scooper4711.chroniclekeeper.record.wealth

/**
 * When a credit given to a 1st-level character below its adventure's range applies (R2.13): a pregen's Chronicle,
 * or GM credit, which the Guide treats as a pregen at the adventure's lowest level. The Guide lets the player apply
 * it at once, with gold as if at 1st level, or hold it until the character reaches that level.
 */
enum class CreditTiming(val rawValue: String) {
    AtOnce("atOnce"),
    Held("held");

    companion object {
        /** The timing with this raw value; null for one this version doesn't know. */
        fun of(rawValue: String): CreditTiming? = entries.firstOrNull { it.rawValue == rawValue }
    }
}

/**
 * The player's choice for a session, or null when they made none or the file holds a value this version doesn't
 * know (a later version's), which counts as no choice.
 */
fun CharacterWealth.creditTiming(key: String): CreditTiming? = creditTimings[key]?.let { CreditTiming.of(it) }

/**
 * Records the player's choice; it stays even when it equals the default, so a later change of default moves nobody
 * who chose. The Swift's `mutating func` returns the changed ledger here.
 */
fun CharacterWealth.setCreditTiming(timing: CreditTiming, key: String): CharacterWealth =
    copy(creditTimings = creditTimings + (key to timing.rawValue))
