package io.github.scooper4711.chroniclekeeper.record.wealth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ItemIconTableTest {
    private val table = ItemIconTable(
        listOf(
            "item\trexard\ticon",
            "pf2e/abc\tpack/Swords/sword 1.png\tpack_Swords_sword-1.heic",
            "sf2e/xyz\tpack/Guns/laser.png\tpack_Guns_laser.heic",
            "broken row",
            "pf2e/empty\tpack/x.png\t",
            ""
        ).joinToString("\n")
    )

    @Test
    fun anItemFindsItsIcon() {
        assertEquals("pack_Swords_sword-1.heic", table.icon("pf2e/abc"))
        assertEquals("pack_Guns_laser.heic", table.icon("sf2e/xyz"))
    }

    @Test
    fun customItemsAndRowsWithoutAnIconHaveNone() {
        assertNull(table.icon(""))
        assertNull(table.icon("pf2e/unknown"))
        assertNull(table.icon("pf2e/empty"))
        assertEquals(2, table.count)
    }

    @Test
    fun everyKindOfLineBreakEndsARow() {
        val rows = listOf("item\trexard\ticon", "a\tx\ta.heic", "b\tx\tb.heic", "c\tx\tc.heic", "d\tx\td.heic")
        val breaks = "\r\n\u2028\u0085"
        val text = rows[0] + "\n" + rows[1] + breaks.substring(0, 2) + rows[2] + breaks[2] + rows[3] + breaks[3] +
            rows[4]
        assertEquals(4, ItemIconTable(text).count)
    }

    @Test
    fun aLaterRowForTheSameItemWins() {
        val text = "item\trexard\ticon\na\tx\tfirst.heic\na\ty\tsecond.heic"
        assertEquals("second.heic", ItemIconTable(text).icon("a"))
    }
}
