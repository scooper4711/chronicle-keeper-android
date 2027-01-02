package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.storage.SecondInstantSerializer
import io.github.scooper4711.chroniclekeeper.record.storage.SortedSetSerializer
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What was read from a chronicle sheet (R1.10). Every field stands alone and is null when it couldn't be read with
 * certainty: an unread field changes nothing in the app.
 */
@Serializable
data class SheetReading(
    /** The adventure's code as `AdventureClassifier` gives it: "6-04", "Quest 14", "Bounty 19". */
    val code: String? = null,
    /** The Organized Play number: the part of a character's number before the dash. */
    val playerNumber: String? = null,
    /** The part of the character's number after the dash ("2001"), which says which of the player's characters. */
    val characterPart: String? = null,
    val xp: Double? = null,
    /** The gold or credits gained, in copper. */
    val funds: Long? = null,
    val eventCode: String? = null,
    val source: Source = Source.Typed,
    /** The warnings about this sheet the user has cleared, by `SheetMismatch.id`; saved in order. */
    @Serializable(with = SortedSetSerializer::class)
    val clearedWarnings: Set<String> = emptySet(),
    /**
     * The adventure's name as a catalog gives it ("Sample Scenario #1-01"), for a sheet whose session paizo.com
     * doesn't list yet (R1.14); null until it has been looked up, and for every other sheet.
     */
    val title: String? = null,
    /** That adventure's levels, from the same catalog. */
    val levels: LevelRange? = null,
    /** The day an unreported sheet's session was played, as `SheetDay` writes it ("2026-11-21"). */
    val playedOn: String? = null,
    /** When an unreported sheet was added. */
    @Serializable(with = SecondInstantSerializer::class)
    val addedAt: Instant? = null,
    /**
     * Where the PDF was filed while its session was unreported, under the library's pending folder
     * ("123456-2001/<id>"): the file follows the reading to its session.
     */
    val pendingFile: String? = null,
    /**
     * Null for a chronicle sheet; `SPREADSHEET` for a session from an import (#310 there). Another word, from a later
     * version, is kept as it is.
     */
    val origin: String? = null
) {
    /**
     * Where the lines came from, which says how far they can be trusted. Nothing but the confirmation screen's
     * sentence branches on it.
     */
    @Serializable
    enum class Source {
        /** The PDF's own text: a sheet a program filled in. It can't be misread. */
        @SerialName("pdfText") PdfText,

        /** Text recognition on a picture of the sheet, handwriting included. It can be misread. */
        @SerialName("recognized") Recognized,

        /**
         * The user typed the values: Android reads nothing from a sheet (requirement A2.2), so this is the source of
         * a new reading. It is not in the Apple app.
         */
        @SerialName("typed") Typed
    }

    /** Whether nothing at all was read. */
    val isEmpty: Boolean
        get() = code == null && playerNumber == null && characterPart == null && xp == null && funds == null &&
            eventCode == null

    companion object {
        /** The `origin` of a session that came from a player's own file. */
        const val SPREADSHEET = "spreadsheet"
    }
}
