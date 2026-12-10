package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.time.Instant

/**
 * Made-up chronicle sheets for the demo account: its first character's newest session has one attached, and its
 * second character has one for a session paizo.com doesn't list yet, so the demo shows both without the user
 * attaching anything.
 *
 * The Swift's `addSheet(to:)` and `addCharacterSheet(to:)` are not ported: they save the sheets in the chronicle
 * library, which comes with the storage package (C8), and they draw the sheets' PDFs, which comes with the app
 * module.
 */
object DemoChronicles {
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
}
