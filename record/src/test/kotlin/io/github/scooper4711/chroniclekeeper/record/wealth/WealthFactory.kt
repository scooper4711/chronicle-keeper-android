package io.github.scooper4711.chroniclekeeper.record.wealth

import java.time.Instant

/** Made-up ledger values for the tests of the wealth types. */
object WealthFactory {
    fun purchase(
        id: String,
        price: Long,
        after: String = "",
        level: Int = 1,
        rarity: Rarity = Rarity.Common,
        second: Long = 0
    ): Purchase = Purchase(
        id = id,
        name = id,
        level = level,
        rarity = rarity,
        unitPrice = price,
        boughtAfter = after,
        addedAt = Instant.ofEpochSecond(second)
    )
}
