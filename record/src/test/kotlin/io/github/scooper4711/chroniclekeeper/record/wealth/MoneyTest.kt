package io.github.scooper4711.chroniclekeeper.record.wealth

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val english = Locale.forLanguageTag("en-US")

class MoneyTest {
    @Test
    fun formatsGold() {
        val cases = listOf(
            1_120L to "11.2 gp", 0L to "0 gp", 125L to "1.25 gp", 5L to "0.05 gp", 50L to "0.5 gp",
            -350L to "\u22123.5 gp", 150_000L to "1,500 gp",
        )
        for ((copper, text) in cases) {
            assertEquals(text, Money.format(copper, Currency.Gold, english), "$copper")
        }
    }

    @Test
    fun formatsCredits() {
        val cases = listOf(
            1_120L to "112 credits", 27_000L to "2,700 credits", 125L to "12.5 credits", 0L to "0 credits",
        )
        for ((copper, text) in cases) {
            assertEquals(text, Money.format(copper, Currency.Credits, english), "$copper")
        }
    }

    @Test
    fun parsesGold() {
        val cases = listOf(
            "11.2" to 1_120L, "11 gp 2 sp" to 1_120L, "11gp, 2sp" to 1_120L, "5 sp" to 50L, "3 cp" to 3L,
            "1,500" to 150_000L, "0.05" to 5L, " 14 " to 1_400L, "14 GP" to 1_400L,
        )
        assertParses(cases, Currency.Gold, english)
    }

    @Test
    fun rejectsWhatIsNotGold() {
        for (text in listOf("", "abc", "-5", "1.234", "5 gold", "5 gp 3", ".", "1.2.3", "11,5", "1,50")) {
            assertNull(Money.parse(text, Currency.Gold, english), "\"$text\"")
        }
    }

    @Test
    fun rejectsWhatGoldCannotHold() {
        val texts = listOf(
            "92233720368547758 gp 8 cp", "92233720368547758.08", "100000000000000000", "9".repeat(41),
            "0.050000000000000000000000000000000000000000001", "5 cr", "5 credits",
            "100000000.01", "100000000 gp 1 cp", "60000000 gp 60000000 gp"
        )
        for (text in texts) assertNull(Money.parse(text, Currency.Gold, english), "\"$text\"")
    }

    @Test
    fun readsTheLargestAmount() {
        assertEquals(10_000_000_000L, Money.parse("100000000", Currency.Gold, english))
        assertEquals(10_000_000_000L, Money.parse("99,999,999 gp 9 sp 10 cp", Currency.Gold, english))
        assertEquals(1_000_000_000L, Money.parse("100,000,000", Currency.Credits, english))
        assertNull(Money.parse("100,000,000.1", Currency.Credits, english))
    }

    @Test
    fun readsGroupingTheSameWayEveryTime() {
        val readings = (0 until 20).map { Money.parse("1,000 000", Currency.Gold, english) }.toSet()
        assertEquals(setOf(100_000_000L), readings)
    }

    @Test
    fun parsesCredits() {
        val cases = listOf(
            "112" to 1_120L, "2,700 credits" to 27_000L, "12.5" to 125L, "150 cr" to 1_500L, "5 credits" to 50L
        )
        assertParses(cases, Currency.Credits, english)
    }

    @Test
    fun rejectsAFractionOfACopperInCredits() {
        assertNull(Money.parse("1.25", Currency.Credits, english))
    }

    @Test
    fun parsesGoldWithACommaDecimalMark() {
        val cases = listOf(
            "11,5" to 1_150L, "11.5" to 1_150L, "1 500" to 150_000L, "1\u00A0500 gp" to 150_000L,
            "11 gp, 2 sp" to 1_120L,
        )
        assertParses(cases, Currency.Gold, Locale.forLanguageTag("nb-NO"))
    }

    @Test
    fun parsesWithAPointForThousands() {
        val german = Locale.forLanguageTag("de-DE")
        val cases = listOf("11,5" to 1_150L, "11.5" to 1_150L, "1.500" to 150_000L, "2.700 credits" to 27_000L)
        for ((text, copper) in cases) {
            val currency = if (text.contains("credits")) Currency.Credits else Currency.Gold
            assertEquals(copper, Money.parse(text, currency, german), "\"$text\"")
        }
    }

    @Test
    fun readsBackWhatItFormats() {
        for (identifier in listOf("nb-NO", "de-DE", "en-US", "fr-FR")) {
            for (copper in listOf(150_000L, 1_120L, 125L, 27_000L)) {
                assertReadsBack(copper, Locale.forLanguageTag(identifier))
            }
        }
    }

    // Android's own tests: what the Apple app's tests leave unsaid.

    @Test
    fun theLargestAmountIsReadAndAnythingAboveItRefused() {
        assertEquals(10_000_000_000, Money.parse("100,000,000", Currency.Gold, english))
        assertEquals(1_000_000_000, Money.parse("100000000 credits", Currency.Credits, english))
        assertNull(Money.parse("100000000.01", Currency.Gold, english))
        assertNull(Money.parse("100000000 gp 1 cp", Currency.Gold, english))
        assertNull(Money.parse("100000000.1", Currency.Credits, english))
    }

    @Test
    fun theLargestAmountThatFitsIsShown() {
        assertEquals("92,233,720,368,547,758.07 gp", Money.format(Long.MAX_VALUE, Currency.Gold, english))
        assertEquals("922,337,203,685,477,580.7 credits", Money.format(Long.MAX_VALUE, Currency.Credits, english))
    }

    @Test
    fun anAmountThatOverflowsIsRefused() {
        val gold = listOf(
            "92233720368547758.08", "100000000000000000", "92233720368547758 gp 8 cp",
            "99999999999999999999999999999999999999999",
        )
        for (text in gold) {
            assertNull(Money.parse(text, Currency.Gold, english), "\"$text\"")
        }
        assertNull(Money.parse("922337203685477580.8", Currency.Credits, english))
    }

    @Test
    fun aNegativeAmountIsShownButNeverRead() {
        assertEquals("\u221292,233,720,368,547,758.08 gp", Money.format(Long.MIN_VALUE, Currency.Gold, english))
        assertEquals("\u221212.5 credits", Money.format(-125L, Currency.Credits, english))
        for (text in listOf("\u22123.5 gp", "\u22125", "-5 gp", "+5")) {
            assertNull(Money.parse(text, Currency.Gold, english), "\"$text\"")
        }
        assertNull(Money.parse("\u221212.5 credits", Currency.Credits, english))
    }

    @Test
    fun anEmptyOrBlankTextIsRefused() {
        for (text in listOf("", "   ", "\t", "\u00A0\u202F", "credits", "gp")) {
            for (currency in Currency.entries) {
                assertNull(Money.parse(text, currency, english), "\"$text\" in $currency")
            }
        }
    }

    @Test
    fun aNumberWithTwoDecimalMarksIsRefused() {
        assertNull(Money.parse("1.2.3", Currency.Credits, english))
        assertNull(Money.parse("1..2", Currency.Gold, english))
        assertNull(Money.parse("1,2,3", Currency.Gold, Locale.forLanguageTag("de-DE")))
        assertNull(Money.parse("1,5,0", Currency.Gold, english))
        assertNull(Money.parse("1,2 gp 3,4", Currency.Gold, Locale.forLanguageTag("sv-SE")))
    }

    @Test
    fun readsBackWhatItFormatsInThreeLocales() {
        val amounts = listOf(0L, 1L, 5L, 125L, 1_120L, 150_000L, 123_456_789L, 1_000_000_000L)
        for (locale in listOf(Locale.US, Locale.GERMANY, Locale.forLanguageTag("sv-SE"))) {
            for (copper in amounts) {
                assertReadsBack(copper, locale)
            }
        }
    }

    /** Which space a locale groups with differs between Java's and Android's locale data: either is read. */
    @Test
    fun everyKindOfSpaceGroupsThousands() {
        for (identifier in listOf("sv-SE", "fr-FR", "nb-NO", "en-US")) {
            for (space in listOf(" ", "\u00A0", "\u202F")) {
                val locale = Locale.forLanguageTag(identifier)
                assertEquals(150_000L, Money.parse("1${space}500", Currency.Gold, locale), "$identifier \"$space\"")
                assertEquals(15_000L, Money.parse("1${space}500 credits", Currency.Credits, locale), identifier)
            }
        }
    }

    @Test
    fun theDeviceFormatLocaleIsTheDefault() {
        val before = Locale.getDefault(Locale.Category.FORMAT)
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY)
            assertEquals("1.500 gp", Money.format(150_000L, Currency.Gold))
            assertEquals(150_000L, Money.parse("1.500", Currency.Gold))
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, before)
        }
    }

    private fun assertParses(cases: List<Pair<String, Long>>, currency: Currency, locale: Locale) {
        for ((text, copper) in cases) {
            assertEquals(copper, Money.parse(text, currency, locale), "\"$text\"")
        }
    }

    @Test
    fun anEditFieldsTextIsReadBackInEveryLocale() {
        val locales = listOf("ar-EG", "en-IN", "hi-IN", "fa-IR", "nb-NO", "de-DE", "fr-FR", "en-US", "bn-BD", "mr-IN")
        for (identifier in locales) {
            for (copper in listOf(123_456_789L, 150_000L, 1_120L, 125L, 5L, 0L)) {
                val locale = Locale.forLanguageTag(identifier)
                for (currency in Currency.entries) {
                    val text = Money.editable(copper, currency, locale)
                    assertTrue(text.none { it.isDigit() && it !in '0'..'9' }, "$locale: $text")
                    assertEquals(copper, Money.parse(text, currency, locale), "$locale: $text")
                }
            }
        }
    }

    @Test
    fun anEditFieldsTextHasNoThousandsSeparator() {
        assertEquals("1234567.5 gp", Money.editable(123_456_750L, Currency.Gold, english))
        assertEquals("1234567,5 gp", Money.editable(123_456_750L, Currency.Gold, Locale.forLanguageTag("de-DE")))
        assertEquals("12345 credits", Money.editable(123_450L, Currency.Credits, Locale.forLanguageTag("en-IN")))
    }

    private fun assertReadsBack(copper: Long, locale: Locale) {
        for (currency in Currency.entries) {
            val text = Money.format(copper, currency, locale)
            assertEquals(copper, Money.parse(text, currency, locale), "$locale: $text")
        }
    }
}
