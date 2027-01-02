package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PurchaseImportTest {
    private val trip = ImportTrip()
    private val adds = LineOutcome.Adds
    private val isThere = LineOutcome.IsThere

    private fun purchases(
        lines: String,
        headings: String = "Character,Item,Price,Quantity,Bought After"
    ): ImportFile = ImportFixture.file("$headings\n$lines")

    @Test
    fun aListedItemGetsWhatTheLineLeavesOut() {
        for (name in listOf("Healing Potion (Minor)", "minor  healing potion", "Healing Potion(minor)")) {
            val preview = trip.preview(purchases("2001,$name,,2,"))
            assertEquals(listOf<LineNote>(LineNote.ListPrice), preview.line(2).notes)
            val purchase = preview.added.single()
            assertEquals(listOf("Healing Potion (Minor)", "potion1"), listOf(purchase.name, purchase.itemID))
            assertEquals(Triple(400L, 1, 2), Triple(purchase.unitPrice, purchase.level, purchase.quantity))
            assertEquals(ImportFixture.now, purchase.addedAt)
        }
    }

    @Test
    fun whatTheLineSaysBeatsTheList() {
        val preview = trip.preview(
            purchases("2001,Wanderer's Staff,120,6,Rare", headings = "Character,Item,Price,Level,Rarity")
        )
        assertEquals(emptyList(), preview.line(2).notes)
        val staff = preview.added.single()
        assertEquals(Triple(12_000L, 6, Rarity.Rare), Triple(staff.unitPrice, staff.level, staff.rarity))
    }

    @Test
    fun anItemOfOnesOwnNeedsAPrice() {
        val file = purchases("2001,Grandmother's Locket,,,\n2001,Odd Ring,5,,\n2001,Laser Pistol,,,")
        val preview = trip.preview(file)
        val needsPrice = waits(WaitReason.NeedsPrice)
        assertEquals(listOf(needsPrice, adds, needsPrice), preview.outcomes)
        assertEquals(listOf(LineNote.NotInList, LineNote.NoLevelOrRarity), preview.line(3).notes)
        trip.answer(2, file) { it.copy(price = 250) }
        trip.answer(4, file) { it.copy(price = Long.MAX_VALUE) }
        assertEquals(listOf(250L, 500L), trip.preview(file).added.map { it.unitPrice })
        assertEquals(needsPrice, trip.preview(file).line(4).outcome)
    }

    @Test
    fun aPriceForSeveralIsNotGuessedAt() {
        val preview = trip.preview(purchases("2001,Candle,,20,\n2001,Candle (10),,2,\n2001,Candle,0.01,20,"))
        assertEquals(listOf(waits(WaitReason.PriceIsForSeveral(10)), adds, adds), preview.outcomes)
        assertEquals(listOf("Candle (10)", "Candle"), preview.added.map { it.name })
    }

    @Test
    fun anItemIDFindsItsItemUnderAnotherName() {
        val preview = trip.preview(
            purchases("2001,My Trusty Blade,sword\n7001,Longsword,sword", headings = "Character,Item,Item ID")
        )
        assertEquals(listOf("sword" to "Longsword"), preview.added.map { it.itemID to it.name })
        assertEquals(waits(WaitReason.NeedsPrice), preview.line(3).outcome)
    }

    @Test
    fun aLineThatCannotBeReadKeepsItsText() {
        val preview = trip.preview(purchases("2001,Rope,a lot,,\n2001,,1,,\n701,Rope,1,,"))
        val expected = listOf(
            waits(WaitReason.Unreadable("Price", "a lot")),
            waits(WaitReason.Missing("Item")),
            LineOutcome.Refused(LineRefusal.NoLedger)
        )
        assertEquals(expected, preview.outcomes)
    }

    @Test
    fun aPurchaseFoundByItsIDKeepsItsValuesAndThePreviewNamesThem() {
        val typed = Purchase(id = "typed", name = "Odd Trinket", level = 2, unitPrice = 400, quantity = 2)
        trip.have { it.add(typed) }
        val before = trip.wealth
        val headings = "Character,Item,Price,Quantity,Bought After,Level,Rarity,Purchase ID"
        val preview = trip.write(purchases("2001,Odd Bauble,5,3,#6-05,4,Rare,typed", headings))
        assertEquals(listOf<LineOutcome>(isThere), preview.outcomes)
        val kept = listOf("Item", "Price", "Quantity", "Bought After", "Level", "Rarity")
        assertEquals<List<LineNote>>(kept.map { LineNote.Keeps(it) }, preview.line(2).notes)
        assertEquals(before, trip.wealth)
        // An empty cell says nothing, and so does the same value.
        val same = trip.preview(purchases("2001,odd  trinket,4,,,,,typed", headings)).line(2)
        assertEquals(isThere, same.outcome)
        assertEquals(emptyList(), same.notes)
    }

    /** A row copied in the spreadsheet to add another purchase keeps the ID. Which one came first must not matter. */
    @Test
    fun twoLinesWithOnePurchaseIDWait() {
        for (isCopyFirst in listOf(true, false)) checkCopiedRow(isCopyFirst)
    }

    private fun checkCopiedRow(isCopyFirst: Boolean) {
        val trip = ImportTrip()
        trip.have { it.add(ImportFixture.purchase("typed", "Odd Trinket", 400)) }
        val rows = listOf("2001,Odd Trinket,4,typed", "2001,Odd Bauble,5,typed")
        val file = purchases(
            (if (isCopyFirst) rows.reversed() else rows).joinToString("\n"), "Character,Item,Price,Purchase ID"
        )
        val waits = waits(WaitReason.SamePurchaseTwice("Odd Trinket"))
        assertEquals(listOf<LineOutcome>(waits, waits), trip.preview(file).outcomes)
        trip.answer(if (isCopyFirst) 2 else 3, file) { it.copy(isAnother = true) }
        val outcomes = trip.write(file).outcomes
        assertEquals(if (isCopyFirst) listOf(adds, isThere) else listOf(isThere, adds), outcomes)
        assertEquals(setOf("Odd Trinket", "Odd Bauble"), trip.wealth.purchases.values.map { it.name }.toSet())
        // The same file once more, without the answer: the copy is known by its line.
        trip.answers = ImportAnswers()
        assertEquals(listOf<LineOutcome>(isThere, isThere), trip.preview(file).outcomes)
    }

    @Test
    fun aCopyWaitsAlsoWhenTheOtherLineCannotBeRead() {
        trip.have { it.add(ImportFixture.purchase("typed", "Odd Trinket", 400)) }
        val file = purchases(
            "2001,Odd Trinket,a lot,typed\n2001,Odd Bauble,5,typed", headings = "Character,Item,Price,Purchase ID"
        )
        assertEquals(waits(WaitReason.SamePurchaseTwice("Odd Trinket")), trip.preview(file).line(3).outcome)
    }

    @Test
    fun aTextTooLongToBeANameWaits() {
        for ((letter, most) in listOf("x" to 500, "\u00E9" to 250)) {
            val (taken, tooLong) = letter.repeat(most) to letter.repeat(most + 1)
            assertEquals(adds, named(taken))
            assertEquals(waits(WaitReason.Unreadable("Item", tooLong)), named(tooLong))
            assertEquals(adds, linked(taken))
            assertEquals(waits(WaitReason.Unreadable("Access Source", tooLong)), linked(tooLong))
        }
    }

    private fun named(text: String): LineOutcome = trip.preview(purchases("2001,$text,1,,")).line(2).outcome

    private fun linked(source: String): LineOutcome = trip.preview(
        purchases("2001,Rope,1,boon,1,$source", "Character,Item,Price,Access Kind,Access ID,Access Source")
    ).line(2).outcome

    @Test
    fun equalLinesAddOnlyWhatIsMissing() {
        trip.have { it.add(ImportFixture.purchase("typed", "Healing Potion (Minor)", 400)) }
        val line = "2001,Minor Healing Potion,4,,\n"
        val file = purchases(line + line + line)
        assertEquals(listOf(isThere, adds, adds), trip.write(file).outcomes)
        assertEquals(3, trip.wealth.purchases.size)
        assertEquals(listOf<LineOutcome>(isThere, isThere, isThere), trip.preview(file).outcomes)
        assertEquals(listOf<LineOutcome>(isThere), trip.preview(purchases(line)).outcomes)
        assertTrue(trip.preview(purchases(line)).changes.isEmpty())
    }

    /** The lines' own IDs: what the player changed since isn't added again or overwritten. */
    @Test
    fun aPurchaseChangedSinceItsImportIsLeftAlone() {
        val file = purchases("2001,Rope,1,,\n2001,Rope,1,,")
        val (first, second) = trip.write(file).added
        trip.have { it.add(first.described(first.item, unitPrice = 300, quantity = 1)) }
        val preview = trip.preview(file)
        assertEquals(listOf<LineOutcome>(isThere, isThere), preview.outcomes)
        assertEquals(listOf(listOf<LineNote>(LineNote.ChangedSince), emptyList()), preview.lines.map { it.notes })
        trip.have { it.remove(second.id) }
        assertEquals(listOf(second.id), trip.preview(file).added.map { it.id })
    }

    @Test
    fun theSameItemAtAnotherPlaceIsAsked() {
        trip.write(purchases("2001,Rope,1,,#6-02"))
        val both = purchases("2001,Rope,1,,#6-02\n2001,Rope,1,,#6-05")
        assertEquals(listOf(isThere, adds), trip.preview(both).outcomes)
        val moved = purchases("2001,Rope,1,,#6-05")
        val place = Landing("1234#1", "#6-02: The Lantern Fair", day = "2026-10-03")
        assertEquals(waits(WaitReason.AtAnotherPlace(place)), trip.preview(moved).line(2).outcome)
        trip.answer(2, moved) { it.copy(isAnother = true) }
        assertEquals(listOf<LineOutcome>(adds), trip.preview(moved).outcomes)
    }

    @Test
    fun aSaleIsFilledInAndNeverChanged() {
        val headings = "Character,Item,Price,Sold After"
        trip.write(purchases("2001,Rope,1,\n2001,Net,1,#6-05", headings))
        val later = trip.write(purchases("2001,Rope,1,#6-05\n2001,Net,1,#6-02\n2001,Net,1,", headings))
        assertEquals(listOf(LineOutcome.Fills(listOf("Sold After")), isThere, adds), later.outcomes)
        assertEquals(listOf<LineNote>(LineNote.Keeps("Sold After")), later.line(3).notes)
        assertEquals(listOf("1234#2", "1234#2"), trip.wealth.purchases.values.mapNotNull { it.soldAfter })
    }

    @Test
    fun aPurchaseIDFindsThePurchaseThatHasIt() {
        trip.have { it.add(ImportFixture.purchase("p1", "Rope", 50)) }
        val preview = trip.write(
            purchases(
                "2001,Rope,9,p1,boon,b1,A Boon,Pip\n2001,Hook,1,p2,,,,",
                "Character,Item,Price,Purchase ID,Access Kind,Access ID,Access Source,Access Character"
            )
        )
        assertEquals(listOf(LineOutcome.Fills(listOf("Access ID")), adds), preview.outcomes)
        assertTrue(LineNote.UnknownID("Purchase ID") in preview.line(3).notes)
        assertEquals("A Boon", trip.wealth.purchases["p1"]?.accessLink?.sourceName)
        assertEquals(50, trip.wealth.purchases["p1"]?.unitPrice)
        assertNull(trip.wealth.purchases["p2"])
    }
}
