package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.screens.MoneyEntry.Outcome
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class MoneyEntryTest {
    private val english = Locale.forLanguageTag("en-US")
    private val gold = Currency.Gold

    @Test
    fun anAmountIsShownForEditingAndNoneIsEmpty() {
        assertEquals("15 gp", MoneyEntry.shown(1_500L, gold, english))
        assertEquals("", MoneyEntry.shown(null, gold, english))
    }

    @Test
    fun theTextShownLeftAloneChangesNothing() {
        assertEquals(Outcome.Unchanged, MoneyEntry.commit(" 15 gp ", 1_500L, gold, english))
        assertEquals(Outcome.Unchanged, MoneyEntry.commit("", null, gold, english))
    }

    @Test
    fun anEmptiedFieldClearsTheAmount() {
        assertEquals(Outcome.Cleared, MoneyEntry.commit("  ", 1_500L, gold, english))
    }

    @Test
    fun aNewAmountIsSavedAndShownAsTheFieldWritesIt() {
        assertEquals(Outcome.Saved(1_120L, "11.2 gp"), MoneyEntry.commit("11 gp 2 sp", 1_500L, gold, english))
        assertEquals(Outcome.Saved(120L, "12 credits"), MoneyEntry.commit("12", null, Currency.Credits, english))
    }

    @Test
    fun textThatIsntMoneyPutsBackWhatTheFieldHad() {
        assertEquals(Outcome.Refused("15 gp"), MoneyEntry.commit("a lot", 1_500L, gold, english))
        assertEquals(Outcome.Refused(""), MoneyEntry.commit("-3", null, gold, english))
    }

    @Test
    fun inArabicTheFieldsOwnTextIsReadBack() {
        val arabic = Locale.forLanguageTag("ar-EG")
        val shown = MoneyEntry.shown(123_450L, gold, arabic)
        assertEquals(Outcome.Unchanged, MoneyEntry.commit(shown, 123_450L, gold, arabic))
        assertEquals(Outcome.Saved(123_460L, MoneyEntry.shown(123_460L, gold, arabic)),
            MoneyEntry.commit(shown.replace("1234.5", "1234.6"), 123_450L, gold, arabic))
    }
}
