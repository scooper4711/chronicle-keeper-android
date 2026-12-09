package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the user keeps for a chronicle sheet moves with it. These tests are the port's own; the Swift has none. */
class SheetTransferTest {
    private val session = SessionFactory.session()
    private val key = session.keyWithinCharacter
    private val sheetKey = UnreportedSheet.key("a")
    private val correction = SessionOverride(track = Track.Slow, xp = 2.0)
    private val reading = UnreportedFactory.reading { it.copy(title = "#6-05: Sample Ashes", pendingFile = "old") }

    private fun settings(vararg purchases: Purchase): CharacterSettings {
        var wealth = CharacterWealth(
            earned = mapOf(sheetKey to 1_400L), sheetReadings = mapOf(sheetKey to reading),
            replays = mapOf(sheetKey to true)
        )
        for (purchase in purchases) wealth = wealth.add(purchase)
        return CharacterSettings(wealth = wealth, overrides = mapOf(sheetKey to correction))
    }

    @Test
    fun takingASheetTakesItsGoldCorrectionAndReplay() {
        val taken = settings().takeSheet(sheetKey)
        assertEquals(SheetTransfer(reading, 1_400, correction, true), taken.transfer)
        assertEquals(CharacterSettings(), taken.settings)
    }

    @Test
    fun takingASheetThatIsntThereChangesNothing() {
        val taken = settings().takeSheet("unreported/none")
        assertNull(taken.transfer)
        assertEquals(settings(), taken.settings)
    }

    @Test
    fun takingASessionTakesBothNamesOfItsCorrectionAndWhatElseIsFiledThere() {
        val own = CharacterSettings(
            wealth = CharacterWealth(earned = mapOf(key to 900L)),
            overrides = mapOf(key to correction, "$key#Sample Hero" to correction, "other" to correction)
        )
        val taken = own.takeSession(key)
        assertEquals(SheetTransfer(null, 900, correction, null), taken.transfer)
        assertEquals(mapOf("other" to correction), taken.settings.overrides)
        assertTrue(taken.settings.wealth.earned.isEmpty())
    }

    @Test
    fun takingASessionWithNothingFiledFindsNothingButStillDropsOlderCorrections() {
        val own = CharacterSettings(overrides = mapOf("$key#Sample Hero" to correction, "other" to correction))
        val taken = own.takeSession(key)
        assertNull(taken.transfer)
        assertEquals(mapOf("other" to correction), taken.settings.overrides)
    }

    @Test
    fun reportedSessionKeysLeaveOutTheUnreportedSheets() {
        val own = settings().let { it.copy(wealth = it.wealth.copy(earned = it.wealth.earned + (key to 5L))) }
        assertEquals(setOf(key), own.reportedSessionKeys)
    }

    @Test
    fun aSheetFiledUnderASessionKeepsTheGoldAndCorrectionTheSessionHas() {
        val own = CharacterSettings(wealth = CharacterWealth(earned = mapOf(key to 900L)))
            .withOverride(SessionOverride(xp = 1.0), session)
        val filed = own.file(settings().takeSheet(sheetKey).transfer!!, session)
        assertEquals(900L, filed.wealth.earned[key])
        assertEquals(SessionOverride(xp = 1.0), filed.overrideFor(session))
        assertEquals(true, filed.wealth.replays[key])
        val kept = assertNotNull(filed.wealth.sheetReadings[key])
        assertTrue(kept.title == null && kept.levels == null && kept.playedOn == null && kept.addedAt == null)
        assertEquals("old", kept.pendingFile)
    }

    @Test
    fun aSheetFiledUnderASessionWithNothingBringsItsOwn() {
        val filed = CharacterSettings().file(settings().takeSheet(sheetKey).transfer!!, session)
        assertEquals(1_400L, filed.wealth.earned[key])
        assertEquals(correction, filed.overrideFor(session))
    }

    @Test
    fun adoptingASheetMovesItsPurchasesAndRecordsTheFile() {
        val bought = Purchase(id = "p", name = "Rope", unitPrice = 5, boughtAfter = sheetKey)
        val sold = bought.copy(id = "q", boughtAfter = "", soldAfter = sheetKey)
        val adopted = settings(bought, sold).adopt(sheetKey, session, pendingFile = "123456-2001/a")
        assertEquals("123456-2001/a", adopted.wealth.sheetReadings[key]?.pendingFile)
        assertNull(adopted.wealth.sheetReadings[sheetKey])
        assertEquals(key, adopted.wealth.purchases["p"]?.boughtAfter)
        assertEquals(key, adopted.wealth.purchases["q"]?.soldAfter)
        assertEquals("", adopted.wealth.purchases["q"]?.boughtAfter)
        assertEquals(2, adopted.wealth.purchaseCount(after = key))
    }

    @Test
    fun adoptingASheetThatIsntThereChangesNothing() {
        assertEquals(CharacterSettings(), CharacterSettings().adopt(sheetKey, session, pendingFile = "x"))
    }

    @Test
    fun relinkingPointsAChronicleLinkAtItsNewSheet() {
        val old = AccessLink(AccessLink.Kind.Chronicle, "123456-2001/unreported/a", "Sample", "A. Player")
        val new = AccessLink(AccessLink.Kind.Chronicle, "123456-2001/1234#1", "Sample", "A. Player")
        val boon = AccessLink(AccessLink.Kind.Boon, old.sourceID, "Sample", "A. Player")
        val wealth = CharacterWealth()
            .add(Purchase(id = "a", name = "A", unitPrice = 1).copy(accessLink = old))
            .add(Purchase(id = "b", name = "B", unitPrice = 1).copy(accessLink = boon))
            .add(Purchase(id = "c", name = "C", unitPrice = 1))
        assertTrue(wealth.hasLink(old.sourceID))
        val relinked = wealth.relink(old.sourceID, new)
        assertEquals(new, relinked.purchases["a"]?.accessLink)
        assertEquals(boon, relinked.purchases["b"]?.accessLink)
        assertNull(relinked.purchases["c"]?.accessLink)
        assertFalse(relinked.hasLink(old.sourceID))
        assertTrue(relinked.hasLink(new.sourceID))
    }
}
