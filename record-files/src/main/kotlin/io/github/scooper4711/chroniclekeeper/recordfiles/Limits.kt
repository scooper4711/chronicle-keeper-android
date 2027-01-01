package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.math.BigDecimal

/**
 * The values a file may bring into the app. A number the app's own fields would never take can't be meant, and a huge
 * one would overflow what is worked out from it, so its line waits like any other that can't be read.
 */
internal object Limits {
    val quantity = 1..999

    /** No item and no character of the games is above level 30. */
    val itemLevel = 0..30
    val characterLevel = 1..30
    val xp = BigDecimal.ZERO..BigDecimal.valueOf(999)

    /** In gold pieces or credits. A thousand purchases of 999 each at this price still add up. */
    val amount = BigDecimal.ZERO..BigDecimal.valueOf(Money.LARGEST_AMOUNT)
}
