package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateText
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.XPSource
import io.github.scooper4711.chroniclekeeper.record.progress.XPText
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate

/** Why a session counts on the track it does (`TrackExplanation`). */
object TrackExplanation {
    fun of(source: TrackSource): String = when (source) {
        TrackSource.Override -> "You set this track."
        TrackSource.Chronicle -> "From the XP on the Chronicle Sheet."
        TrackSource.Inferred -> "Worked out from the reputation the session gave."
        TrackSource.CampaignRule -> "The campaign had no slow track when this was played."
        TrackSource.CharacterDefault ->
            "The character's default track: the session doesn't show which track it was."
    }
}

/** A session's numbers spelled out, for the adventures table's help and the session's details. */
object SessionExplanation {
    /**
     * Why a held Chronicle, or a pregen's, shows the level it does (R2.6, R2.13); empty when there's nothing to say.
     */
    fun heldChronicle(progress: SessionProgress): String {
        if (progress.countsBelowLevel) return belowLevel(progress)
        val pregen = progress.pregenLevel
        if (pregen != null) return pregenNote(progress, pregen)
        val level = progress.waitsForLevel
        if (level != null) {
            return "The character was level ${progress.levelWhenPlayed} when this was played, below the " +
                "adventure's level range. The Guide to Organized Play holds a Chronicle like this until the " +
                "character reaches level $level. It applies then."
        }
        if (!progress.isOutOfLevelRange) return ""
        if (!progress.wasHeld) {
            return "GM credit given to a 1st-level character, below the adventure's level range. The Guide to " +
                "Organized Play treats it as a pregen of the adventure's lowest level, which a 1st-level character " +
                "can apply at once, with gold as if at 1st level."
        }
        return "The character was level ${progress.levelWhenPlayed} when this was played, below the adventure's " +
            "level range. The Guide to Organized Play held its Chronicle until the character reached level " +
            "${progress.creditLevel}, and it applied then."
    }

    /** The flag on a session the player lets count below its level, in words (Stephen, 2026-12-24). */
    private fun belowLevel(progress: SessionProgress): String {
        val counted = "Counted at level ${progress.levelWhenPlayed}, below "
        val range = AdventureClassifier.levelRange(progress.session.adventure)
        if (progress.isOutOfLevelRange && range != null) {
            return counted + "this adventure's levels (${range.shortText})."
        }
        return counted + "the pregen's level (${progress.heldLevel})."
    }

    private fun pregenNote(progress: SessionProgress, pregen: Int): String {
        val level = progress.waitsForLevel
        return when {
            level != null ->
                "Played as a level $pregen pregen. The Guide to Organized Play holds its Chronicle until the " +
                    "character reaches level $level. It applies then."
            progress.wasHeld ->
                "Played as a level $pregen pregen. The Guide to Organized Play held its Chronicle until the " +
                    "character reached level ${progress.creditLevel}, and it applied then."
            progress.levelWhenPlayed == 1 ->
                "Played as a level $pregen pregen and given to a 1st-level character: the Chronicle applies at " +
                    "once, with gold as if at 1st level."
            else -> ""
        }
    }

    /** Why some XP didn't count, or that the XP is an estimate; empty when there is nothing to say. */
    fun xp(progress: SessionProgress): String {
        val duplicate = progress.duplicate
        if (duplicate != null && !progress.counts) return DuplicateText.explanation(duplicate, isReplayed = false)
        if (progress.waitsForLevel != null) return ""
        if (progress.xpLost > 0) {
            return "${XPText.of(progress.xpLost)} XP didn't count: the character's level can't pass this " +
                "adventure's own highest level (see the Guide to Organized Play's \"Applying Credit\")."
        }
        return when (progress.xpSource) {
            XPSource.Estimated -> "Estimated from the Achievement Points"
            XPSource.Chronicle -> "From the Chronicle Sheet"
            XPSource.Rules, XPSource.Override -> ""
        }
    }
}

/** How a session's date reads (`SessionDateText`). */
object SessionDateText {
    /** What a session without a date shows. */
    const val NO_DAY = "\u2014"

    /** "Sep 26, 2024", or a dash when neither paizo.com nor the session's event dates it. */
    fun day(date: SessionDate, formats: DayFormats): String = date.day?.let(formats.abbreviated::format) ?: NO_DAY

    /** What TalkBack reads for a date: the day, and "estimated" for one that was worked out. */
    fun label(date: SessionDate, formats: DayFormats): String =
        if (date.isInferred) "${day(date, formats)}, estimated" else day(date, formats)

    /** Why a date is marked as worked out. Some events have no name on paizo.com. */
    fun explanation(eventName: String): String {
        val event = eventName.ifEmpty { "its event" }
        return "paizo.com has no date for this session, so it's shown on the last day of $event, " +
            "when a convention's Chronicles apply."
    }
}
