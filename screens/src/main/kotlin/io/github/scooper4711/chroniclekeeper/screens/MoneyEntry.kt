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
    /** What becomes of the text typed. */
    sealed interface Outcome {
        /** Nothing was changed: the text is what the field showed. */
        data object Unchanged : Outcome

        /** The text was emptied: no amount. */
        data object Cleared : Outcome

        /** A new amount, with the text the field shows for it now. */
        data class Saved(val amount: Long, val text: String) : Outcome

        /** The text doesn't read as money: the field shows `text`, what it had, again. */
        data class Refused(val text: String) : Outcome
    }

    /** The field's text for `amount`; empty for none. */
    fun shown(amount: Long?, currency: Currency, locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): String =
        amount?.let { Money.editable(it, currency, locale) }.orEmpty()

    /** What the field makes of `typed`, given the `amount` it was showing. */
    fun commit(
        typed: String,
        amount: Long?,
        currency: Currency,
        locale: Locale = Locale.getDefault(Locale.Category.FORMAT)
    ): Outcome {
        val trimmed = typed.trim()
        val was = shown(amount, currency, locale)
        return when {
            trimmed == was -> Outcome.Unchanged
            trimmed.isEmpty() -> Outcome.Cleared
            else -> Money.parse(trimmed, currency, locale)
                ?.let { Outcome.Saved(it, Money.editable(it, currency, locale)) }
                ?: Outcome.Refused(was)
        }
    }
}
