package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.currency
import io.github.scooper4711.chroniclekeeper.recordfiles.SessionsFile
import io.github.scooper4711.chroniclekeeper.recordfiles.SessionsFile.Heading
import io.github.scooper4711.chroniclekeeper.recordfiles.trouble

/** Fills what is empty for one session from its line. What the player has stays. */
internal class SessionFiller(
    change: SessionChange,
    private val settings: CharacterSettings,
    private val calculator: ProgressCalculator
) {
    var change: SessionChange = change
        private set
    private val headings = mutableListOf<String>()
    private val said = mutableListOf<LineNote>()
    private val key = change.key
    private val wealth = settings.wealth

    /** The headings of what was filled. */
    val filled: List<String>
        get() = headings

    val notes: List<LineNote>
        get() = said

    fun fill(row: SessionsFile.Row, campaign: Campaign) {
        fillMoney(row, campaign)
        val number = new(row.knownChronicle.value, wealth.chronicleNumbers[key], Heading.Chronicle)
        row.chronicleFrom.trouble(Heading.ChronicleFrom)?.let { said.add(LineNote.NotTaken(it.heading, it.text)) }
        change = change.copy(
            chronicleNumber = number,
            // A "No" says nothing that isn't so already.
            replay = new(row.replay.value.takeIf { it == true }, wealth.replays[key], Heading.Replay),
            pregenLevel = new(row.pregenLevel.value, wealth.pregenLevels[key], Heading.PregenLevel),
            creditTiming = timing(row.creditApplied.value)
        )
        change = change.copy(correction = correction(row.track.value, row.xp.value?.toDouble()))
        val gameMaster = row.gameMaster.value
        if (change.reading != null && gameMaster != null) notTaken(Heading.GameMaster, gameMaster)
        if ((row.sessionID.value ?: key) != key) said.add(LineNote.UnknownID(Heading.SessionID.heading))
    }

    private fun fillMoney(row: SessionsFile.Row, campaign: Campaign) {
        // Gold of a campaign without a ledger would never be seen.
        if (ItemGame.of(campaign) == null) {
            row.gold.value?.let { notTaken(Heading.Gold, "$it") }
            row.earnedIncome.value?.let { notTaken(Heading.EarnedIncome, "$it") }
            return
        }
        val currency = CampaignRules(campaign).currency
        val earned = row.gold.copper(currency, Heading.Gold)
        val income = row.earnedIncome.copper(currency, Heading.EarnedIncome)
        change = change.copy(
            earned = new(earned, wealth.earned[key], Heading.Gold),
            earnedIncome = new(income, wealth.earnedIncome[key], Heading.EarnedIncome)
        )
    }

    private fun timing(word: String?): String? {
        if (word == null || CreditTiming.of(word) != null) {
            return new(word, wealth.creditTimings[key], Heading.CreditApplied)
        }
        notTaken(Heading.CreditApplied, word)
        return null
    }

    /** XP and track are kept only where they differ from what the app works out, with the line's other values in. */
    private fun correction(track: Track?, xp: Double?): SessionOverride? {
        val existing = settings.overrideFor(change.session) ?: SessionOverride()
        var correction = existing
        if (track != null && worked(correction).track != track) {
            correction = correction.copy(track = new(track, existing.track, Heading.Track) ?: existing.track)
        }
        if (xp != null && worked(correction).xp != xp) {
            correction = correction.copy(xp = new(xp, existing.xp, Heading.XP) ?: existing.xp)
            // A typed XP sets the sheet aside, and with it the track the sheet gave.
            if (track != null && existing.track == null && worked(correction).track != track) {
                correction = correction.copy(track = track)
                headings.add(Heading.Track.heading)
            }
        }
        return correction.takeIf { it != existing }
    }

    /** What the app makes of the session with this correction. */
    private fun worked(correction: SessionOverride): SessionProgress {
        val corrected = change.appliedTo(settings)
            .withOverride(correction.takeIf { it != SessionOverride() }, change.session)
        return calculator.progress(change.session, corrected)
    }

    private fun notTaken(column: Heading, text: String) {
        said.add(LineNote.NotTaken(column.heading, text))
    }

    /** The file's value where the app has none. */
    private fun <Value : Any> new(value: Value?, existing: Value?, column: Heading): Value? {
        if (value == null || value == existing) return null
        if (existing != null) {
            said.add(LineNote.Keeps(column.heading))
            return null
        }
        headings.add(column.heading)
        return value
    }
}
