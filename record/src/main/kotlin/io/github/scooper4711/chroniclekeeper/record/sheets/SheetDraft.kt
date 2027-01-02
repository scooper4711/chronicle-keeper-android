package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.adventures.AdventureCode
import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.record.progress.XPText
import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.time.Instant

/** A value of a sheet that the user confirms (R1.11). */
enum class SheetField {
    CharacterNumber,
    Xp,
    Funds,

    /** The scenario number, which the user confirms only for a sheet added ahead of its report (R1.14). */
    Code
}

/**
 * The confirmation's fields as the user sees and edits them (R1.11): text, filled with what was read and empty
 * where nothing was. An empty field is a value left unread, which changes nothing in the app. A sheet added ahead
 * of its report also has its scenario number and the day it was played, which make its session (R1.14).
 *
 * Immutable: the Swift's `subscript` setter and `refill` return a changed copy here (`with`, `refilled`). The
 * Swift's `init(reading:currency:)` is `SheetDraft.of`.
 */
data class SheetDraft(
    /** "123456-2001", or only the part after the dash. */
    val characterNumber: String = "",
    val xp: String = "",
    /** Gold or credits, written as the ledger writes them. */
    val funds: String = "",
    /** The scenario number: "6-04", "Quest 14", "Bounty 19". */
    val code: String = "",
    /**
     * The day played, for a sheet added ahead of its report; null for a reported session's sheet, whose day
     * paizo.com gives.
     */
    val day: Instant? = null
) {
    operator fun get(field: SheetField): String = when (field) {
        SheetField.CharacterNumber -> characterNumber
        SheetField.Xp -> xp
        SheetField.Funds -> funds
        SheetField.Code -> code
    }

    /** This draft with one field replaced; the Swift's subscript setter. */
    fun with(field: SheetField, value: String): SheetDraft = when (field) {
        SheetField.CharacterNumber -> copy(characterNumber = value)
        SheetField.Xp -> copy(xp = value)
        SheetField.Funds -> copy(funds = value)
        SheetField.Code -> copy(code = value)
    }

    /** The fields holding text that isn't a value: the sheet can't be kept until they are corrected or emptied. */
    fun unreadableFields(currency: Currency): Set<SheetField> {
        val fields = linkedSetOf<SheetField>()
        if (numberParts == null) fields.add(SheetField.CharacterNumber)
        if (!isEmpty(xp) && xpValue == null) fields.add(SheetField.Xp)
        if (!isEmpty(funds) && fundsValue(currency) == null) fields.add(SheetField.Funds)
        if (!isEmpty(code) && codeValue == null) fields.add(SheetField.Code)
        return fields
    }

    /** Whether the scenario number is filled in, which a sheet added ahead of its report can't do without. */
    val hasCode: Boolean
        get() = codeValue != null

    /**
     * What was read, with the fields as the user left them. A field that can't be read counts as empty. From here on it
     * is a chronicle sheet's, also when an import had made the session.
     */
    fun reading(correcting: SheetReading, currency: Currency): SheetReading {
        val (player, part) = numberParts ?: Pair(null, null)
        // The number is asked for only on a sheet added ahead of its report; an empty field leaves what was read.
        return correcting.copy(
            playerNumber = player,
            characterPart = part,
            xp = xpValue,
            funds = fundsValue(currency),
            code = codeValue ?: correcting.code,
            playedOn = day?.let { SheetDay.text(it) } ?: correcting.playedOn,
            origin = null
        )
    }

    /**
     * Takes the fields of a sheet read again (after turning the page), except where the user has typed something
     * else than what was read before.
     */
    fun refilled(fresh: SheetDraft, replacing: SheetDraft): SheetDraft =
        SheetField.entries.fold(this) { draft, field ->
            if (draft[field] == replacing[field]) draft.with(field, fresh[field]) else draft
        }

    // MARK: - Values

    private val xpValue: Double?
        get() = SheetNumber.xp(xp)

    private val codeValue: String?
        get() = AdventureCode.typed(code)

    private fun fundsValue(currency: Currency): Long? = Money.parse(funds, currency)

    /**
     * The two parts of the character number; both null for an empty field, and null (the whole pair) when the text
     * isn't a number. One number alone is the character's part when it follows a dash or is short enough to be one,
     * otherwise the Organized Play number.
     */
    private val numberParts: Pair<String?, String?>?
        get() {
            val text = PageText.trimmedOfSpaces(characterNumber)
            if (!text.all { it in '0'..'9' || it in NUMBER_SEPARATORS }) return null
            val runs = SheetNumber.digitRuns(text)
            return when (runs.size) {
                0 -> if (text.isEmpty()) Pair(null, null) else null
                1 -> if (isPart(runs[0], text)) Pair(null, runs[0]) else Pair(runs[0], null)
                2 -> Pair(runs[0], runs[1])
                else -> null
            }
        }

    private fun isEmpty(text: String): Boolean = PageText.trimmedOfSpaces(text).isEmpty()

    companion object {
        /** Spaces, hyphens and en dashes (U+2013) between the parts of a character number. */
        private const val NUMBER_SEPARATORS = " -\u2013"

        /** A character's own part of the number has at most four digits: "701", "2001". */
        private const val LONGEST_PART = 4

        /** The fields filled with what was read; empty where nothing was. */
        fun of(reading: SheetReading, currency: Currency): SheetDraft {
            val player = reading.playerNumber ?: ""
            val part = reading.characterPart ?: ""
            return SheetDraft(
                characterNumber = if (player.isEmpty()) part else "$player-$part",
                xp = reading.xp?.let(XPText::of) ?: "",
                funds = reading.funds?.let { Money.format(it, currency) } ?: "",
                code = reading.code ?: ""
            )
        }

        private fun isPart(run: String, text: String): Boolean {
            val followsADash = text.firstOrNull()?.let { it == '-' || it == '\u2013' } ?: false
            return followsADash || (run.length <= LONGEST_PART && text == run)
        }
    }
}

/**
 * What was read, on one line: "4 XP (middle dot) 11.2 gp (middle dot) character 123456-2001", with only the values
 * that were read.
 */
fun SheetReading.summary(currency: Currency): String {
    val number = listOfNotNull(playerNumber, characterPart).joinToString("-")
    val parts = listOfNotNull(
        xp?.let { "${XPText.of(it)} XP" },
        funds?.let { Money.format(it, currency) },
        if (number.isEmpty()) null else "character $number"
    )
    return if (parts.isEmpty()) "nothing could be read for certain" else parts.joinToString(" \u00B7 ")
}
