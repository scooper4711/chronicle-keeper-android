package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.util.Locale

/**
 * A money amount typed by hand (`MoneyField`): what the field shows for an amount, and what becomes of what was
 * typed when the field is left or Done is pressed. Empty means none; text that doesn't read as money is put back as
 * it was.
 *
 * Not the Swift's: the field holds `Money.editable`'s text, in Latin digits and without grouping, where the Swift's
 * holds `Money.format`'s, which `parse` can't read back in Arabic or Indian locales.
 */
object MoneyEntry {
    /** The field's text for `amount`; empty for none. */
    fun shown(amount: Long?, currency: Currency, locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): String =
        amount?.let { Money.editable(it, currency, locale) }.orEmpty()

    /** What the field makes of `typed`, given the `amount` it was showing. */
    fun commit(
        typed: String,
        amount: Long?,
        currency: Currency,
        locale: Locale = Locale.getDefault(Locale.Category.FORMAT)
    ): TypedOutcome<Long> {
        val trimmed = typed.trim()
        val was = shown(amount, currency, locale)
        return when {
            trimmed == was -> TypedOutcome.Unchanged
            trimmed.isEmpty() -> TypedOutcome.Cleared
            else -> Money.parse(trimmed, currency, locale)
                ?.let { TypedOutcome.Saved(it, Money.editable(it, currency, locale)) }
                ?: TypedOutcome.Refused(was)
        }
    }
}
