package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What a line of a backup does to what the app has: nothing may be lost without a word. */
class RestoredLineTest {
    private val potion = RecordFixture.potion
    private val reading = RecordFixture.reading

    private fun purchase(text: String, existing: Purchase? = potion): Purchase? =
        PurchasesFile.rows(table(text)).first().restored(existing, Currency.Gold)

    private fun sheet(text: String): SheetReading? =
        SheetsFile.rows(table(text)).first().restored(reading, Currency.Gold)

    @Test
    fun aMissingColumnKeepsWhatThePurchaseHas() {
        assertEquals(potion.withQuantity(5), purchase("Purchase ID,Quantity\np2,5\n"))
    }

    @Test
    fun aLinkKeepsTheNamesWhoseColumnsAreMissing() {
        assertEquals(potion, purchase("Purchase ID,Access Kind\np2,aLaterKind\n"))
        val other = purchase("Purchase ID,Access Kind,Access ID\np2,aLaterKind,boon 7\n")?.accessLink
        assertEquals("boon 7", other?.sourceID)
        assertEquals("", other?.sourceName)
        assertNull(assertNotNull(purchase("Purchase ID,Access Kind\np2,\n")).accessLink)
        val first = purchase("Purchase ID,Access Kind\np2,boon\n", potion.unlinked())?.accessLink
        assertEquals("", first?.sourceID)
    }

    @Test
    fun aPurchaseThatCannotBeReadWaits() {
        val cells = listOf(
            "Quantity\np2,1.5", "Rarity\np2,Uncomon", "Level\np2,high", "Price\np2,lots", "Price\np2,0.001",
            "Quantity\np2,0", "Quantity\np2,1000", "Quantity\np2,-1", "Level\np2,31", "Level\np2,-1", "Price\np2,-1",
            "Price\np2,90000000000000000", "Bought After\np2,somewhere", "Added\np2,yesterday"
        )
        for (cell in cells) assertNull(purchase("Purchase ID,$cell"), cell)
    }

    @Test
    fun aPurchaseIsNeverPutOverAnother() = assertNull(purchase("Purchase ID,Quantity\np9,5\n"))

    @Test
    fun aNewPurchaseNeedsWhatEveryPurchaseHas() {
        val whole = purchase("Purchase ID,Item,Price,Bought After ID\np9,Oil,0.01,start\n", existing = null)
        assertEquals(Purchase(id = "p9", name = "Oil", unitPrice = 1, addedAt = Purchase.DISTANT_PAST), whole)
        val lacking = listOf(
            "Purchase ID,Item,Price\np9,Oil,0.01\n", "Purchase ID,Item,Bought After ID\np9,Oil,start\n",
            "Purchase ID,Price,Bought After ID\np9,1,start\n", "Item,Price,Bought After ID\nOil,0.01,start\n"
        )
        for (text in lacking) assertNull(purchase(text, existing = null), text)
    }

    @Test
    fun aMissingColumnKeepsWhatTheSheetHas() {
        assertEquals(reading.copy(xp = 4.0), sheet("Session ID,XP\n1234#1,4\n"))
    }

    @Test
    fun anEmptyCellEmptiesTheSheetsField() {
        assertEquals(reading.copy(title = null), sheet("Session ID,Title\n1234#1,\n"))
    }

    /** The Apple app doesn't know "typed" and reads it as recognized; this app knows all three. */
    @Test
    fun aSourceNobodyKnowsNeedsChecking() {
        val sources = mapOf(
            "typed" to SheetReading.Source.Typed, "dreamed" to SheetReading.Source.Recognized,
            "" to SheetReading.Source.Recognized
        )
        for ((word, source) in sources) {
            assertEquals(source, sheet("Session ID,Source\n1234#1,$word\n")?.source, word)
        }
    }

    @Test
    fun aSheetThatCannotBeReadWaits() {
        val cells = listOf(
            "XP\n1234#1,four", "Scenario\n1234#1,the fair", "Played On\n1234#1,2/4/2026", "Levels\n1234#1,4 to 1",
            "Levels\n1234#1,low", "Levels\n1234#1,1 to 31", "Levels\n1234#1,0 to 4",
            "Gold\n1234#1,lots", "Gold\n1234#1,-4", "Gold\n1234#1,100000001",
            "Added\n1234#1,yesterday", "XP\n1234#1,-1", "XP\n1234#1,1000"
        )
        for (cell in cells) assertNull(sheet("Session ID,$cell"), cell)
    }

    @Test
    fun aQuantityThatCannotBeReadKeepsItsText() {
        for (text in listOf("1,50", "1.5", "007,5", "1000")) {
            val row = PurchasesFile.rows(table("Purchase ID;Quantity\np2;$text\n")).first()
            assertEquals(Cell.Unreadable(text), row.quantity)
        }
    }

    @Test
    fun aFractionOfACopperKeepsItsText() {
        for (text in listOf("0,001", "0.001 gp")) {
            val row = PurchasesFile.rows(table("Purchase ID;Price\np2;$text\n")).first()
            assertEquals(Cell.Unreadable(text), row.price)
        }
    }

    /**
     * No way into the app takes an amount below zero. Should a record have one all the same, it is written as a text,
     * and its line waits instead of changing anything.
     */
    @Test
    fun aNegativeAmountIsNeverWrittenAsANumber() {
        val settings = RecordFixture.settings.mapValues { (_, own) ->
            val purchases = own.wealth.purchases.mapValues { (_, purchase) ->
                purchase.described(purchase.item, unitPrice = -500, purchase.quantity)
            }
            own.copy(wealth = own.wealth.copy(purchases = purchases))
        }
        val data = PurchasesFile.data(RecordFixture.roster(settings).characters)
        val row = PurchasesFile.rows(CSVTable.of(data)).first { it.purchaseID.value == "p2" }
        assertEquals(Cell.Unreadable("'-5"), row.price)
        assertNull(row.restored(potion, Currency.Gold))
    }

    /** What is worked out from it must not overflow: here it would do so without a sign. */
    @Test
    fun theMostAFileMayBringStillAddsUp() {
        val most = assertNotNull(purchase("Purchase ID,Price,Quantity\np2,100000000,999\n"))
        Math.multiplyExact(most.cost, 1000L)
    }

    @Test
    fun anAmountNobodyMeansLeavesTheSessionAlone() {
        for (amount in listOf("-1", "100000001", "99999999999999999999999999999")) {
            val row = SessionsFile.rows(table("Session ID,Gold,Earned Income\n1234#1,$amount,$amount\n")).first()
            assertEquals(Cell.Unreadable(amount), row.gold)
            assertEquals(Cell.Unreadable(amount), row.earnedIncome)
            val settings = RecordFixture.settings.getValue(RecordFixture.VALERIA)
            assertEquals(settings, row.restored(settings, "1234#1", RecordFixture.sessions[0], Currency.Gold))
        }
    }

    @Test
    fun aLevelOrAnXPNobodyHasIsNotRead() {
        val rows = SessionsFile.rows(table("Session ID,Pregen Level,XP\n1234#1,31,1000\n1234#2,0,-1\n"))
        assertEquals(listOf("31", "0").map { Cell.Unreadable(it) }, rows.map { it.pregenLevel })
        assertEquals(listOf("1000", "-1").map { Cell.Unreadable(it) }, rows.map { it.xp })
        val row = CharactersFile.rows(table("Character,Starting Level,Starting Gold\n2001,0,-5\n")).first()
        assertEquals(Cell.Unreadable("0"), row.startingLevel)
        assertEquals(Cell.Unreadable("-5"), row.startingGold)
    }

    /** Any text of a stranger's file, such as an ID, is in the next backup. */
    @Test
    fun anImportedIDIsNeverWrittenAsAFormula() {
        val formula = "=HYPERLINK(\"https://example.com\")"
        val settings = RecordFixture.settings.mapValues { (_, own) ->
            val purchases = own.wealth.purchases.mapValues { (_, purchase) ->
                purchase.described(purchase.item.copy(id = formula), purchase.unitPrice, purchase.quantity)
            }
            own.copy(wealth = own.wealth.copy(purchases = purchases))
        }
        val cells = CSVText.rows(PurchasesFile.data(RecordFixture.roster(settings).characters)).flatMap { it.cells }
        assertEquals(List(4) { "'$formula" }, cells.filter { "HYPERLINK" in it })
    }

    /** The app makes a path of both names, and moves or deletes the file there. */
    @Test
    fun aNameThatLeadsAwayIsNotRead() {
        val names = listOf(
            "../../Chronicles/123456-2001/1234#1", "123456-2001/../x", "/etc/passwd", "x", "a/b/c", "a/", ".hidden/x",
            "a\\b/c", "a:b/c", "a/b\u0007c"
        )
        for (name in names) {
            val sheet = SheetsFile.rows(table("Session ID,File\n1234#1,$name\n")).first()
            assertEquals(Cell.Unreadable(name), sheet.file)
            val character = CharactersFile.rows(table("Character,Portrait\n2001,../$name\n")).first()
            assertEquals(Cell.Unreadable("../$name"), character.portrait)
        }
    }
}
