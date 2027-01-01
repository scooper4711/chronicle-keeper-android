package io.github.scooper4711.chroniclekeeper.recordfiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CSVTextTest {
    private fun cells(text: String): List<List<String>> = CSVText.rows(text.toByteArray()).map { it.cells }

    private val twoByTwo = listOf(listOf("a", "b"), listOf("c", "d"))

    @Test
    fun everyCellComesBackAsItWas() {
        val rows = listOf(
            listOf("Name", "Notes", ""),
            listOf("Pip, the \"Brave\"", "two\nlines\r\nand three", " spaces "),
            listOf("\u0141ucja \u30EB\u30FC\u30B7\u30FC \uD83C\uDFB2", "semi;colon\tand tab", "'")
        )
        assertEquals(rows, CSVText.rows(CSVText.data(rows)).map { it.cells })
    }

    @Test
    fun excelSeesThatItIsUTF8() {
        val start = CSVText.data(listOf(listOf("A"))).take(3)
        assertEquals(listOf(0xEF, 0xBB, 0xBF).map { it.toByte() }, start)
    }

    @Test
    fun everySeparatorAndLineEndIsRead() {
        val texts = listOf("a,b\r\nc,d\r\n", "a,b\nc,d", "a,b\rc,d\r", "a;b\nc;d\n", "a\tb\nc\td")
        for (text in texts) assertEquals(twoByTwo, cells(text), text)
    }

    @Test
    fun aSemicolonFileKeepsItsDecimalCommas() {
        assertEquals(listOf(listOf("Item", "Price"), listOf("Rope", "0,5")), cells("Item;Price\nRope;0,5\n"))
    }

    @Test
    fun aSeparatorInAQuotedHeadingDoesNotCount() {
        assertEquals(listOf(listOf("a;b;c", "d"), listOf("1", "2")), cells("\"a;b;c\",d\n1,2"))
    }

    /** A line of separators alone says nothing, so the next one shows the separator. */
    @Test
    fun aBlankLineOnTopDoesNotSayTheSeparator() {
        assertEquals(listOf(listOf(";;;"), listOf("a", "b")), cells(";;;\na,b"))
    }

    @Test
    fun rowsAreNumberedAsASpreadsheetShowsThem() {
        val rows = CSVText.rows("a\n\"one\ntwo\"\n\nb\n".toByteArray())
        assertEquals(listOf(1, 2, 3, 4), rows.map { it.number })
        assertTrue(rows[2].isBlank)
    }

    @Test
    fun excelsUnicodeTextIsRead() {
        for (charset in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            val rows = CSVText.rows("\uFEFFa\t\u00DF\n".toByteArray(charset))
            assertEquals(listOf("a", "\u00DF"), rows.single().cells)
        }
    }

    @Test
    fun aFileThatIsNoTableSaysWhy() {
        assertEquals(2, assertFailsWith<UnreadableTable.OpenQuote> { cells("a\n\"b\nc") }.row)
        assertFailsWith<UnreadableTable.Empty> { cells("\n , \n") }
        assertFailsWith<UnreadableTable.Empty> { cells("") }
        assertFailsWith<UnreadableTable.NotUnicode> { CSVText.rows(byteArrayOf(0x61, 0xE9.toByte(), 0x2C)) }
    }

    @Test
    fun theFormulaGuardComesOffAgain() {
        val texts = listOf("=1+1", "+5", "-3", "@home", "\tx", "'=quoted", "''-", "plain", "'tis", "", "a=b")
        for (text in texts) assertEquals(text, FormulaGuard.unguarded(FormulaGuard.guarded(text)))
    }

    @Test
    fun aFormulaIsNeverWrittenAsOne() {
        assertEquals("'=HYPERLINK(\"x\")", FormulaGuard.guarded("=HYPERLINK(\"x\")"))
        assertEquals("Rope", FormulaGuard.guarded("Rope"))
        val data = CSVText.data(listOf("Item", "=1+1", "-3", "Rope").map(::listOf))
        assertEquals(listOf("Item", "'=1+1", "'-3", "Rope"), CSVText.rows(data).flatMap { it.cells })
    }
}

class CSVTableTest {
    @Test
    fun columnsAreFoundByHeadingInAnyOrder() {
        val table = table("\n PRICE ,bought after,Item\n4, 3 ,Rope\n,,\n5\n")
        assertEquals(listOf(3, 5), table.lines.map { it.number })
        assertEquals("Rope", table.lines[0].text("Item"))
        assertEquals("3", table.lines[0].text("Bought After"))
        assertTrue(table.has("Price"))
    }

    @Test
    fun anEmptyCellAndAMissingColumnAreTwoThings() {
        val line = table("Item,Price\nRope\n").lines.first()
        assertEquals("", line.text("Price"))
        assertEquals(null, line.text("Level"))
    }

    @Test
    fun unknownHeadingsAreNamedAsTheyAreWritten() {
        assertEquals(listOf("My Mood"), table("Item,My Mood,\nRope,good,").headingsBesides(listOf("item")))
    }

    @Test
    fun theSameHeadingTwiceIsRefused() {
        assertEquals("item", assertFailsWith<UnreadableTable.HeadingTwice> { table("Item,item\na,b") }.heading)
    }

    /** What a page can offer as the columns of a file made by hand. */
    @Test
    fun everyFileNamesItsHeadings() {
        val files = BackupTrip.files()
        val headings = listOf(
            CharactersFile.headings, SessionsFile.headings, PurchasesFile.headings, SheetsFile.headings
        )
        BackupTrip.names.zip(headings).forEach { (name, expected) ->
            assertEquals(expected, CSVTable.of(files.getValue(name)).headings)
        }
    }
}
