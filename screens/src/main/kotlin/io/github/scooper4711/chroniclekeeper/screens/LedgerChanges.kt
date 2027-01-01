package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth

// What the player sets for one session and can take back, each kept under the session's key.

/** The ledger with the session played as a pregen of this level; null for the character itself (R2.13). */
internal fun CharacterWealth.withPregenLevel(level: Int?, key: String): CharacterWealth =
    copy(pregenLevels = pregenLevels.with(key, level))

/** The ledger with this number typed for the session's Chronicle; null for one that the app counts (R2.15). */
internal fun CharacterWealth.withChronicleNumber(number: Int?, key: String): CharacterWealth =
    copy(chronicleNumbers = chronicleNumbers.with(key, number))

private fun Map<String, Int>.with(key: String, value: Int?): Map<String, Int> =
    if (value == null) this - key else this + (key to value)
