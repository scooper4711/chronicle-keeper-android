package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.math.BigDecimal

/**
 * The values a file may bring into the app. A number the app's own fields would never take can't be meant, and a huge
 * one would overflow what is worked out from it, so its line waits like any other that can't be read.
 */
internal object Limits {
    /** No character of the games is above level 30. */
    val characterLevel = 1..30
    val xp = BigDecimal.ZERO..BigDecimal.valueOf(999)

    /** In gold pieces or credits. */
    val amount = BigDecimal.ZERO..BigDecimal.valueOf(Money.LARGEST_AMOUNT)

    /**
     * The longest text of a purchase, in bytes of UTF-8, as it is stored: one letter can be many bytes. A name takes
     * far less; a longer text is a note in the wrong column, or a broken file.
     */
    const val TEXT_BYTES = 500
}
