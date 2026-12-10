package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetChecker
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The demo's chronicle sheets, as the roster and the sheet checker see them. The Swift suite runs on the store and
 * also looks for the sheets' files in the library: those assertions come with the store, and so does the suite's
 * third test, which only looks at a file.
 */
class DemoChroniclesTest {
    private val roster: CharacterRoster = DemoAccount.snapshot().let { snapshot ->
        CharacterRoster(snapshot.characters, snapshot.sessions, DemoWealth.settings)
    }

    /** Pip has a sheet for a session paizo.com doesn't list yet (R1.14), of an adventure Valeria has played. */
    @Test
    fun theDemoHasASheetAheadOfItsReport() {
        val pip = character("Pip Underbough")
        val unreported = assertNotNull(pip.sessions.firstOrNull { !it.isReported })
        assertEquals(1, pip.unreportedCount)
        assertEquals("#6-05: Ashes Over Highhelm (1\u20134)", unreported.session.adventure.titleWithLevels)
        assertEquals(1_400L, pip.settings.wealth.earned[DemoChronicles.unreportedKey])
        assertTrue(SheetChecker(pip, roster).warnings(unreported.session).isEmpty())
    }

    /** The demo's sheet names Pip's number on Valeria's session, and its gold is in her ledger. */
    @Test
    fun theDemosSheetHasAReadingWithAWarningToClear() {
        val valeria = assertNotNull(roster.characters.firstOrNull())
        val newest = assertNotNull(valeria.sessions.firstOrNull()).session
        assertEquals(DemoChronicles.SESSION_KEY, newest.keyWithinCharacter)
        val warnings = SheetChecker(valeria, roster).warnings(newest)
        assertEquals(listOf(SheetMismatch.Kind.Character), warnings.map { it.kind })
        assertTrue(warnings.first().message.contains("Pip Underbough"))
        assertNotNull(DemoChronicles.reading.funds)
        assertEquals(DemoChronicles.reading.funds, valeria.settings.wealth.earned[DemoChronicles.SESSION_KEY])
    }

    private fun character(name: String): CharacterRecord =
        assertNotNull(roster.characters.firstOrNull { it.name == name }, name)
}
