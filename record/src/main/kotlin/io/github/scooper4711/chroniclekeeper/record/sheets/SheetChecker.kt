package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateText
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.XPSource
import io.github.scooper4711.chroniclekeeper.record.progress.XPText
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.currency

/**
 * One way a chronicle sheet disagrees with paizo.com's record of its session, or with the ledger (R1.12). Reports
 * and hand-filled sheets both hold mistakes, so it is a warning the user clears and never a block.
 *
 * The Swift's `init(_:value:message:)`, which makes the ID from the kind and the sheet's own value, is `of`.
 */
data class SheetMismatch(
    val kind: Kind,
    /** Names the kind and the sheet's own value, so a sheet read again with another value warns again. */
    val id: String,
    /** The disagreement, in words. */
    val message: String
) {
    enum class Kind(val rawValue: String) {
        /** The sheet names another character than the session was reported for. */
        Character("character"),

        /**
         * The sheet is for another adventure than the session; or, for a sheet added ahead of its report, for an
         * adventure paizo.com already lists for the character.
         */
        Adventure("adventure"),

        /** The sheet's XP isn't what paizo.com's record gives, or isn't XP the adventure can give. */
        Xp("xp"),

        /** The sheet's gold or credits aren't what the ledger has for the adventure. */
        Funds("funds")
    }

    companion object {
        fun of(kind: Kind, value: String, message: String): SheetMismatch =
            SheetMismatch(kind, "${kind.rawValue}:$value", message)
    }
}

/** Compares what was read from a chronicle sheet with the session it is attached to and with the ledger (R1.12). */
class SheetChecker(private val record: CharacterRecord, roster: CharacterRoster) {
    private val calculator = ProgressCalculator(record.campaign, roster.eventDates)

    /** The user's characters' names by number, to name the one a sheet is for. The first of two with a number. */
    private val names: Map<String, String> = buildMap {
        for (character in roster.characters) putIfAbsent(character.id, character.name)
    }

    /** The warnings about a session's sheet that the user hasn't cleared; none for a session without a reading. */
    fun warnings(session: PlayedSession): List<SheetMismatch> {
        val reading = record.settings.wealth.sheetReadings[session.keyWithinCharacter] ?: return emptyList()
        return mismatches(reading, session).filter { it.id !in reading.clearedWarnings }
    }

    /**
     * Every way a reading disagrees with a session, cleared or not: the confirmation shows them before the reading
     * is kept, so a misread is corrected there (R1.11).
     */
    fun mismatches(reading: SheetReading, session: PlayedSession): List<SheetMismatch> =
        listOfNotNull(
            character(reading, session), adventure(reading, session), xp(reading, session), funds(reading, session)
        )

    // MARK: - Each warning

    /**
     * Only the character's own part of the number is compared: every character of a player shares the Organized
     * Play part, and names get mangled.
     */
    private fun character(reading: SheetReading, session: PlayedSession): SheetMismatch? {
        // Swift's split leaves out empty pieces.
        val number = record.id.split("-", limit = 2).filter { it.isNotEmpty() }
        val part = reading.characterPart
        if (part == null || number.size != 2 || part == number[1]) return null
        val sheets = named("${number[0]}-$part", part)
        val own = named(record.id, number[1])
        val whose = if (session.isReported) "paizo.com reported this session for $own." else "You added it to $own."
        return SheetMismatch.of(
            SheetMismatch.Kind.Character, part, "The sheet is for character number $sheets. $whose"
        )
    }

    /** "2002, Sample Friend", or only the number when it isn't one of the user's characters. */
    private fun named(number: String, shownAs: String): String = names[number]?.let { "$shownAs, $it" } ?: shownAs

    /**
     * A session whose title has no code can't be compared. No adventure number is typed for a reported session on
     * Android, so `reading.code` is null there and only a sheet added ahead of its report is compared.
     */
    private fun adventure(reading: SheetReading, session: PlayedSession): SheetMismatch? {
        if (!session.isReported) return alreadyEarned(reading, session)
        val code = reading.code ?: return null
        val reported = AdventureClassifier.code(session.adventure) ?: return null
        if (code == reported) return null
        return SheetMismatch.of(
            SheetMismatch.Kind.Adventure, code,
            "The sheet is for $code. This session is ${session.adventure.shownTitle}."
        )
    }

    /**
     * A character earns an adventure's Chronicle once, GM credit included (R2.12). So a sheet added ahead of its
     * report warns when the character already has a session of its adventure: one paizo.com lists, or another sheet
     * added ahead of its report that counts first. Keeping it stays possible: the number may be misread, a Replay
     * may cover the session, or paizo.com may move it to another character (R1.14).
     */
    private fun alreadyEarned(reading: SheetReading, session: PlayedSession): SheetMismatch? {
        val code = reading.code ?: return null
        val earlier = earlierCopy(code, session) ?: return null
        val place = if (earlier.isReported) "listed" else "added"
        return SheetMismatch.of(
            SheetMismatch.Kind.Adventure, "$place:$code", DuplicateText.alreadyEarned(earlier)
        )
    }

    /**
     * A session paizo.com lists comes first. Of two sheets that wait for their report, only the one that counts
     * later warns, in R2.12's order; a sheet not kept yet is the later one.
     */
    private fun earlierCopy(code: String, besides: PlayedSession): SessionProgress? {
        val others = record.sessions.filter { progress ->
            progress.id != besides.id && AdventureClassifier.code(progress.session.adventure) == code
        }
        others.firstOrNull { it.isReported }?.let { return it }
        val own = record.sessions.firstOrNull { it.id == besides.id } ?: return others.firstOrNull()
        return own.duplicate?.let { duplicate -> others.firstOrNull { it.id == duplicate.earlierSessionID } }
    }

    /**
     * XP the adventure can't give isn't counted (R2.11), and the warning says so. Otherwise the sheet's XP is
     * compared with what paizo.com's record alone gives, and only where that is no guess: the Guide's XP for the
     * adventure's kind, on a track the reputation or the campaign's rules settle.
     *
     * The ID holds the XP as Kotlin writes a `Double` ("4.0"), which is what Swift's `String(Double)` gives for
     * every XP a sheet can hold.
     */
    private fun xp(reading: SheetReading, session: PlayedSession): SheetMismatch? {
        val xp = reading.xp ?: return null
        val kind = AdventureClassifier.kind(session.adventure)
        val withSheet = CharacterSettings(
            wealth = CharacterWealth(sheetReadings = mapOf(session.keyWithinCharacter to reading))
        )
        val written = XPText.of(xp)
        if (calculator.sheetCredit(session, kind, withSheet) == null) {
            return SheetMismatch.of(
                SheetMismatch.Kind.Xp, xp.toString(),
                "The sheet gives $written XP, which this adventure can't give, so it isn't counted."
            )
        }
        // A session paizo.com doesn't list has no record to compare with.
        if (!session.isReported) return null
        val reported = calculator.progress(session, CharacterSettings())
        val isCertain = reported.xpSource == XPSource.Rules && reported.trackSource != TrackSource.CharacterDefault
        if (!isCertain || reported.xp == xp) return null
        return SheetMismatch.of(
            SheetMismatch.Kind.Xp, xp.toString(),
            "The sheet gives $written XP. paizo.com's record gives ${XPText.of(reported.xp)}."
        )
    }

    /** An empty field in the ledger is filled from the sheet and never disagrees with it (R5.11). */
    private fun funds(reading: SheetReading, session: PlayedSession): SheetMismatch? {
        val funds = reading.funds ?: return null
        val typed = record.settings.wealth.earned[session.keyWithinCharacter] ?: return null
        if (typed == funds) return null
        val currency = CampaignRules(record.campaign).currency
        return SheetMismatch.of(
            SheetMismatch.Kind.Funds, funds.toString(),
            "The sheet gives ${Money.format(funds, currency)}. The ledger has ${Money.format(typed, currency)}."
        )
    }
}
