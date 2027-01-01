package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val BASE = "https://paizo.com"

private fun fixtureBoons(): List<Boon> = BoonsPageParser.boons(Fixture.text("boons"), BASE)

class BoonsPageParserTest {
    @Test
    fun readsEveryPurchasedBoonAndSkipsThePurchaseForms() {
        val boons = fixtureBoons()
        assertEquals(
            listOf("Valeria Stonebrook", "Valeria Stonebrook", "Pip Underbough", "Pip Underbough", "Someone Else"),
            boons.map { it.characterName }
        )
        assertEquals("Envoy's Alliance Gear", boons[1].name)
        assertTrue(boons[1].summary.startsWith("Gain access to Envoy's Alliance gear"))
    }

    @Test
    fun readsQuantityAndUses() {
        val potion = fixtureBoons()[3]
        assertTrue(potion.quantity == 2 && potion.isConsumable && potion.remainingUses == 3)
        val gear = fixtureBoons()[1]
        assertTrue(gear.quantity == 1 && !gear.isConsumable && gear.remainingUses == null)
    }

    @Test
    fun linksResolveAgainstPaizoAndKeyByCharacterAndReward() {
        val boon = fixtureBoons()[0]
        // Read by hand: the link has spaces in it, which `java.net.URI` refuses.
        val address = boon.downloadURL.substringBefore("?")
        assertTrue(address.startsWith("https://paizo.com/"))
        assertTrue(address.endsWith("/wa/downloadBoonPDF"))
        assertEquals("c1000test1/r200000test", boon.id)
    }

    @Test
    fun aPageWithoutTheBoonTableHasNoBoons() {
        assertTrue(BoonsPageParser.boons("<table><tr><th>Other</th></tr></table>", BASE).isEmpty())
    }

    @Test
    fun aBoonWithoutKeysIsKeyedByName() {
        val boon = Boon(BoonFields(characterName = "Pip", name = "Wayfinder"))
        assertEquals("Pip/Wayfinder", boon.id)
    }

    @Test
    fun readsABoonRowWhoseNumbersAreNotNumbers() {
        val boon = BoonsPageParser.boons(boonTable("Sample Hero", "x", "NaN"), BASE).single()
        assertEquals(1, boon.quantity)
        assertNull(boon.remainingUses)
        assertFalse(boon.isConsumable)
    }

    @Test
    fun skipsABoonRowWithoutALink() {
        assertTrue(BoonsPageParser.boons(boonTable("Sample Hero", "1", "2", link = ""), BASE).isEmpty())
        assertTrue(BoonsPageParser.boons(boonTable("Sample Hero", "1", "2", link = "<a>Download</a>"), BASE).isEmpty())
    }

    private fun boonTable(character: String, quantity: String, uses: String, link: String = DOWNLOAD): String = """
        <table>
        <tr><th>Character</th><th>Name</th><th>Description</th><th>Quantity</th><th>Consumable</th><th>Uses</th>
        <th>Download</th></tr>
        <tr><td>$character</td><td>Sample Boon</td><td>Sample.</td><td>$quantity</td><td>no</td><td>$uses</td>
        <td>$link</td></tr>
        </table>
    """.trimIndent()

    private companion object {
        const val DOWNLOAD = """<a href="/boon?character=c1&amp;reward=r1">Download</a>"""
    }
}
