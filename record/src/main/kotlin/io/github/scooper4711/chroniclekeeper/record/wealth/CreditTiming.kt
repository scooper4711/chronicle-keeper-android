package io.github.scooper4711.chroniclekeeper.record.wealth

/** When a Chronicle below the level it would wait for applies (R2.13). */
enum class CreditTiming(val rawValue: String) {
    /**
     * At once if the character is at 1st level, with gold as if at 1st level, which the Guide allows for a pregen's
     * Chronicle and for GM credit. Above 1st level it counts as no choice.
     */
    AtOnce("atOnce"),

    /** Once the character reaches the level, as the Guide says. */
    Held("held"),

    /**
     * At the character's level when it was played, by the player's word against the Guide's rule: the app may have
     * the level wrong. It is flagged in words wherever it counts below the level (Stephen, 2026-12-24).
     */
    WhenPlayed("whenPlayed");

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
