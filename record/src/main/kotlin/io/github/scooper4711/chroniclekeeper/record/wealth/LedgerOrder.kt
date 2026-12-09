package io.github.scooper4711.chroniclekeeper.record.wealth

/**
 * Where each adventure falls in the order credit was banked, so a sale can be kept after its purchase.
 * Starting gold (the empty key) comes first; a key no adventure has any more comes last.
 */
class LedgerOrder(
    /** The adventures' `keyWithinCharacter`, oldest first by `SessionProgress.applyOrder`. */
    keys: List<String>
) {
    private val positions: Map<String, Int> = buildMap {
        keys.forEachIndexed { index, key -> if (key !in this) put(key, index + 1) }
        put("", 0)
    }

    fun position(of: String): Int = positions[of] ?: Int.MAX_VALUE

    /** The later of two keys. */
    fun later(first: String, second: String): String = if (position(second) > position(first)) second else first
}
