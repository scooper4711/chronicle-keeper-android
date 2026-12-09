package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Made-up items: "Testsword" and its relatives stand for the longsword and longbow of the Swift tests. */
class ItemPriceListTest {
    private val list = ItemPriceList(
        listOf(
            PricedItem("1", ItemGame.Pathfinder, "Testsword", level = 0, price = 100),
            PricedItem("2", ItemGame.Pathfinder, "Cold Iron Testsword", level = 2, price = 4_000),
            PricedItem("3", ItemGame.Pathfinder, "Testbow", level = 0, price = 6_000),
            PricedItem("4", ItemGame.Starfinder, "Testsword Blade", level = 1, price = 50)
        )
    )

    private fun ids(text: String, game: ItemGame, limit: Int = 8): List<String> =
        list.suggestions(text, game, limit).map { it.id }

    @Test
    fun namesStartingWithTheTextComeFirst() {
        assertEquals(listOf("1", "2"), ids("testsword", ItemGame.Pathfinder))
    }

    @Test
    fun everyTypedWordMustMatch() {
        assertEquals(listOf("2"), ids("iron sword", ItemGame.Pathfinder))
        assertTrue(ids("  ", ItemGame.Pathfinder).isEmpty())
    }

    @Test
    fun onlyTheGamesItemsAndOnlyUpToTheLimit() {
        assertEquals(listOf("4"), ids("test", ItemGame.Starfinder))
        assertEquals(listOf("3"), ids("test", ItemGame.Pathfinder, limit = 1))
    }

    @Test
    fun aPickedItemBecomesAPurchase() {
        val purchase = list.items[1].purchase(after = "1234#1", quantity = 2)
        assertTrue(purchase.itemID == "2" && purchase.name == "Cold Iron Testsword")
        assertTrue(purchase.cost == 8_000L && purchase.level == 2 && purchase.boughtAfter == "1234#1")
    }

    /** Tapers are 1 cp for 10: a purchase counts batches, so two of them cost 2 cp, not 20. */
    @Test
    fun anItemSoldInBatchesIsBoughtByTheBatch() {
        val tapers = PricedItem("5", ItemGame.Pathfinder, "Sample Taper", level = 0, price = 1, batchSize = 10)
        val purchase = tapers.purchase(after = "", quantity = 2)
        assertEquals("Sample Taper (10)", purchase.name)
        assertTrue(purchase.unitPrice == 1L && purchase.cost == 2L)
        assertEquals("Testsword", list.items[0].purchaseName)
    }

    @Test
    fun itemsAreFoundByID() {
        assertEquals("Testbow", list.item("3")?.name)
        assertNull(list.item("missing"))
    }

    @Test
    fun campaignsMapToTheirGame() {
        assertEquals(ItemGame.Pathfinder, ItemGame.of(Campaign.Pathfinder2))
        assertEquals(ItemGame.Starfinder, ItemGame.of(Campaign.Starfinder2))
        assertNull(ItemGame.of(Campaign.Pathfinder1))
        // The Swift also reads the bundled list here; `record/` has none (see `ItemPriceList`).
        assertTrue(ItemPriceList(emptyList()).items.isEmpty())
    }

    @Test
    fun aListIsReadFromTheTextOfItemsJson() {
        val json = """
            [{"id":"pf2e/a","game":"pf2e","name":"Sample Charm","level":3,"price":700,"batchSize":1,
              "rarity":"Rare","source":"Sample Book","extra":true},
             {"id":"sf2e/b","game":"sf2e","name":"Sample Gadget","level":1,"price":50,"batchSize":10,
              "rarity":"mythic","source":""}]
        """.trimIndent()
        val items = ItemPriceList.fromJson(json).items
        assertEquals(
            PricedItem("pf2e/a", ItemGame.Pathfinder, "Sample Charm", 3, 700, 1, Rarity.Rare, "Sample Book"),
            items[0]
        )
        assertEquals(Rarity.Uncommon, items[1].rarity)
        assertEquals("Sample Gadget (10)", items[1].purchaseName)
    }

    @Test
    fun aListThatCantBeReadIsEmpty() {
        val missingKey = """[{"id":"x","game":"pf2e","name":"Sample","level":1,"price":1}]"""
        val unknownGame = """[{"id":"x","game":"zz9","name":"Sample","level":1,"price":1,"batchSize":1,""" +
            """"rarity":"common","source":""}]"""
        for (text in listOf("", "not json", "{}", missingKey, unknownGame)) {
            assertTrue(ItemPriceList.fromJson(text).items.isEmpty(), "for: $text")
        }
    }

    @Test
    fun theFirstItemWithAnIDWins() {
        val twice = ItemPriceList(
            listOf(
                PricedItem("1", ItemGame.Pathfinder, "First", level = 0, price = 1),
                PricedItem("1", ItemGame.Pathfinder, "Second", level = 0, price = 2)
            )
        )
        assertEquals("First", twice.item("1")?.name)
    }
}
