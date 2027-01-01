package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateText
import io.github.scooper4711.chroniclekeeper.record.progress.SessionCaption
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.progress.XPText
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import java.time.Instant

/** One session's row (`AdventureCells`): what each cell says, for the six columns and for the two-line layout. */
data class AdventureRowState(
    val sessionId: String,
    val characterId: String,
    /** The adventure's title with its levels. */
    val title: String,
    /** A session paizo.com doesn't list yet is in another color. */
    val isReported: Boolean,
    val date: SessionDate,
    val eventName: String,
    /** The Chronicle's number, or a dash, and what TalkBack reads for it. */
    val number: String,
    val numberLabel: String,
    val level: LevelCellState,
    /** "Scenario", for the two-line layout. */
    val kind: String,
    /** "Scenario · 4 XP · 2 Rep", under the title in the columns, and what its help says. */
    val caption: String,
    val captionHelp: String,
    /** The reputation as a number, or a dash. */
    val reputation: String,
    val xp: XpCellState,
    val badges: List<RowBadge>,
    val track: TrackCellState,
    val progress: ProgressCellState,
    /** The caption's parts that need the user's day format (see `status`). */
    private val credit: CreditNote,
    internal val applyOrder: Int,
    /** The free rewards this session earned that the character hasn't claimed; the sparkle by its title. */
    val claimable: List<ClaimableReward> = emptyList()
) {
    /** The small line right under the title (`status`); null when there is nothing to say. */
    fun status(formats: DayFormats): String? = line(credit.kind(formats), credit.repeated)

    /** The same line where the number has no column: it starts with "Chronicle 7" (`showsNumberUnderTitle`). */
    fun statusWithNumber(formats: DayFormats): String? =
        line(credit.number, credit.kind(formats), credit.repeated)

    private fun line(vararg facts: String?): String? {
        val parts = facts.filterNotNull()
        return if (parts.isEmpty()) null else parts.joinToString(" \u00B7 ")
    }

    /** The date's text; the dash when it has no day. */
    fun dayText(formats: DayFormats): String = SessionDateText.day(date, formats)

    /** What TalkBack reads for the date. */
    fun dateLabel(formats: DayFormats): String = SessionDateText.label(date, formats)

    /** Why the date is marked as worked out; null for a date paizo.com gave. */
    val dateExplanation: String?
        get() = if (date.isInferred) SessionDateText.explanation(eventName) else null

    companion object {
        fun of(progress: SessionProgress, record: CharacterRecord): AdventureRowState {
            val session = progress.session
            return AdventureRowState(
                sessionId = progress.id,
                characterId = record.id,
                title = session.adventure.titleWithLevels,
                isReported = progress.isReported,
                date = progress.date,
                eventName = session.eventName,
                number = ChronicleNumberText.cell(progress),
                numberLabel = ChronicleNumberText.label(progress),
                level = LevelCellState.of(progress),
                kind = progress.kind.displayName,
                caption = SessionCaption.text(progress, CampaignRules(record.campaign).hasFactions),
                captionHelp = SessionExplanation.xp(progress),
                reputation = session.reputation?.let(XPText::of) ?: SessionDateText.NO_DAY,
                xp = XpCellState.of(progress),
                badges = RowBadge.of(progress),
                track = TrackCellState.of(progress, record.settings.overrideFor(session)?.track),
                progress = ProgressCellState.of(progress, record.level.xpPerLevel),
                credit = CreditNote.of(progress, record),
                applyOrder = progress.applyOrder
            )
        }
    }
}

/**
 * The words of the small line under the title: the Chronicle's number, "GM credit", or that paizo.com doesn't list the
 * session yet, then that it is a repeat. The unreported words hold the day the sheet was added, which the user's
 * format writes.
 */
class CreditNote private constructor(
    private val isReported: Boolean,
    private val isGameMaster: Boolean,
    private val addedAt: Instant?,
    /** "Chronicle 7"; null for a session that earned none. */
    val number: String?,
    /** "Already played Mar 4, 2025 · needs a Replay", or "Replay of Mar 4, 2025"; null for a session that counts. */
    val repeated: String?
) {
    fun kind(formats: DayFormats): String? = when {
        !isReported -> UnreportedText.caption(addedAt, formats.monthAndDayPattern)
        isGameMaster -> GM_CREDIT
        else -> null
    }

    companion object {
        const val GM_CREDIT = "GM credit"

        fun of(progress: SessionProgress, record: CharacterRecord): CreditNote {
            val session = progress.session
            val reading = record.settings.wealth.sheetReadings[session.keyWithinCharacter]
            return CreditNote(
                isReported = session.isReported,
                isGameMaster = session.isGameMaster,
                addedAt = reading?.addedAt,
                number = ChronicleNumberText.short(progress),
                repeated = progress.duplicate?.let { DuplicateText.caption(it, progress.isReplayed) }
            )
        }
    }
}

/** The level the credit landed at: "3", or "3*" for a held Chronicle (see `ProgressCellState` for how far in). */
data class LevelCellState(
    val text: String,
    /** Why a held Chronicle shows the level it does; empty for any other. */
    val help: String,
    val label: String
) {
    companion object {
        fun of(progress: SessionProgress): LevelCellState {
            val isMarked = progress.isOutOfLevelRange || progress.wasHeld || progress.countsBelowLevel
            val help = SessionExplanation.heldChronicle(progress)
            // A Chronicle that waits is always held (`wasHeld`), so an unmarked one has applied.
            if (!isMarked) {
                return LevelCellState("${progress.creditLevel}", help, "Level ${progress.creditLevel} when played")
            }
            // The flag in words is what TalkBack reads, too.
            val label = if (progress.countsBelowLevel) help else markedLabel(progress)
            return LevelCellState("${progress.creditLevel}*", help, label)
        }

        private fun markedLabel(progress: SessionProgress): String {
            if (progress.waitsForLevel != null) return SessionFactText.level(progress)
            val why = progress.pregenLevel?.let { "as a level $it pregen" } ?: "outside the adventure's level range"
            return "Credited at level ${progress.creditLevel}: played at level ${progress.levelWhenPlayed}, $why"
        }
    }
}

/**
 * The XP the Chronicle awards, as the Guide's rules give it, and "(4 lost)", "(not counted)" or "(counted at level
 * 2)" beside it.
 */
data class XpCellState(val text: String, val lostNote: String?, val help: String) {
    companion object {
        fun of(progress: SessionProgress) = XpCellState(
            text = XPText.of(progress.xp),
            lostNote = SessionCaption.note(progress).ifEmpty { null },
            help = SessionExplanation.xp(progress)
        )
    }
}

/**
 * "10/12" with a short bar: what actually counted, which is less than the XP awarded for a held Chronicle (R2.7); a
 * dash and no bar for a held Chronicle that hasn't applied yet, which moved the character nowhere (R2.13).
 */
data class ProgressCellState(val text: String, val label: String, val fraction: Double, val isApplied: Boolean = true) {
    companion object {
        const val NOT_APPLIED = "Not applied yet"

        fun of(progress: SessionProgress, perLevel: Double): ProgressCellState {
            if (progress.waitsForLevel != null) return ProgressCellState("\u2013", NOT_APPLIED, 0.0, isApplied = false)
            val into = XPText.of(progress.creditProgress)
            val whole = XPText.of(perLevel)
            return ProgressCellState("$into/$whole", "$into of $whole XP into the level", fraction(progress, perLevel))
        }

        private fun fraction(progress: SessionProgress, perLevel: Double): Double =
            minOf(progress.creditProgress / perLevel, 1.0)
    }
}

/** The track menu (`trackMenu`): the button's text and help, and the choices with the current one checked. */
data class TrackCellState(
    /** "Normal", with a bullet after it when the user set the track. */
    val label: String,
    val help: String,
    val choices: List<TrackChoice>
) {
    companion object {
        const val WORK_IT_OUT = "Work It Out"

        /** `override` is the track the user chose for the session, or null for none. */
        fun of(progress: SessionProgress, override: Track?): TrackCellState {
            val mark = if (progress.trackSource == TrackSource.Override) " \u2022" else ""
            val choices = listOf(TrackChoice(WORK_IT_OUT, null, override == null)) +
                Track.entries.map { TrackChoice(it.displayName, it, it == override) }
            return TrackCellState(progress.track.displayName + mark, TrackExplanation.of(progress.trackSource), choices)
        }
    }
}

/** One choice of the track menu: no override (`track` null) or a track. */
data class TrackChoice(val text: String, val track: Track?, val isChecked: Boolean)

/** A mark beside a title: a session paizo.com doesn't list yet, a repeat, or a repeat a Replay covers. */
enum class RowBadge(val text: String, val help: String) {
    Unreported(UnreportedText.BADGE, UnreportedText.BADGE_HELP),
    Repeat(DuplicateText.BADGE, DuplicateText.BADGE_HELP),
    Replay(DuplicateText.REPLAY_BADGE, DuplicateText.REPLAY_BADGE_HELP);

    companion object {
        fun of(progress: SessionProgress): List<RowBadge> {
            val unreported = if (progress.isReported) emptyList() else listOf(Unreported)
            val duplicate = when {
                progress.duplicate == null -> emptyList()
                progress.isReplayed -> listOf(Replay)
                else -> listOf(Repeat)
            }
            return unreported + duplicate
        }
    }
}
