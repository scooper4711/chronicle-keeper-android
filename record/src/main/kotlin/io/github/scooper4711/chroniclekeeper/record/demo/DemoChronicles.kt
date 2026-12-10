package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.saveCharacterSheet
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.time.Instant

/**
 * Made-up chronicle sheets for the demo account: its first character's newest session has one attached, and its
 * second character has one for a session paizo.com doesn't list yet, so the demo shows both without the user
 * attaching anything.
 *
 * The sheets' PDFs are drawn by the app module, which hands `addSheet` its drawing of a page of text: the Swift's
 * `DemoBoons.page` (CoreGraphics and CoreText) is not ported here.
 */
object DemoChronicles {
    /**
     * The demo's chronicle PDFs' folder in the session's temporary folder; read from here by the app's list of the
     * folders it hands PDFs on from, as `DemoBoons.FOLDER` is.
     */
    const val FOLDER = "Demo Chronicles"

    /** That session's key among its character's sessions (`PlayedSession.keyWithinCharacter`). */
    const val SESSION_KEY = "9007#7"

    /**
     * What the demo's sheet is taken to say (R1.10): gold, which fills the ledger's field, and the number of
     * another demo character, so the demo has a warning to read and clear (R1.12).
     */
    val reading: SheetReading = SheetReading(
        source = SheetReading.Source.PdfText,
        code = "6-20",
        playerNumber = DemoAccount.PLAYER_NUMBER,
        characterPart = "2002",
        xp = 4.0,
        funds = 30 * Money.COPPER_PER_GOLD
    )

    /** The key of the sheet the demo's second character has ahead of its report (R1.14). */
    val unreportedKey: String = UnreportedSheet.key("demo-sheet")

    /**
     * What that sheet is taken to say: an adventure the first character has played, so the demo knows its name
     * and levels without a catalog, added two days before the demo's account was read.
     */
    val unreportedReading: SheetReading = SheetReading(
        source = SheetReading.Source.PdfText,
        code = "6-05",
        playerNumber = DemoAccount.PLAYER_NUMBER,
        characterPart = "2002",
        xp = 4.0,
        funds = 14 * Money.COPPER_PER_GOLD,
        addedAt = Instant.ofEpochSecond(DemoAccount.READ_AT_SECONDS - 2 * DemoAccount.SECONDS_PER_DAY),
        // A fixed day, not the device's reading of `added`: the same in every time zone (and in the port's vectors).
        playedOn = "2026-11-16"
    )

    /**
     * Puts the sheets in the library, where the store finds them like any the user attached. They go in before the
     * store looks, as the demo account is read more than once while the demo starts. `page` draws a one-page PDF
     * of the text it is given.
     */
    fun addSheet(library: ChronicleLibrary, page: (String) -> ByteArray) {
        val account = DemoAccount.snapshot()
        val roster = CharacterRoster(account.characters, account.sessions, DemoWealth.settings)
        val newest = roster.characters.firstOrNull()?.let { record ->
            record.sessions.firstOrNull()?.let { Pair(record, it.session) }
        }
        val unreported = roster.characters.flatMap { record ->
            record.sessions.filter { !it.isReported }.map { Pair(record, it.session) }
        }
        for ((record, session) in listOfNotNull(newest) + unreported) {
            val sheet = page(
                "Chronicle Sheet\n\n${session.adventure.title}\n${record.name}\n\n" +
                    "Demo chronicle: not a real Organized Play document."
            )
            library.save(sheet, library.file(record.id, session))
        }
        addCharacterSheet(library, page)
    }

    /** Morrow Ashgrove's character sheet is a PDF (R3.3), so the demo shows a sheet kept as a file. */
    internal fun addCharacterSheet(library: ChronicleLibrary, page: (String) -> ByteArray) {
        val number = "${DemoAccount.PLAYER_NUMBER}-2003"
        val sheet = page("Character Sheet\n\nMorrow Ashgrove\n\nDemo character sheet: not a real character.")
        library.saveCharacterSheet(sheet, "Morrow Ashgrove.pdf", number)
    }
}
