package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateText
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord

/**
 * One session's own page (`SessionDetailView`): the adventure as the subject, the Game Master as the sender, and
 * everything the table's row abbreviates spelled out as the text. The chronicle sheet below it is package E5's.
 */
data class SessionDetailState(
    val sessionId: String,
    val characterId: String,
    /** The top bar's title (`navigationTitle`): the adventure's title without its levels. */
    val title: String,
    /** At the top of an unreported session's page: where its numbers come from; null for a reported one. */
    val unreportedBanner: String?,
    val duplicate: DuplicateBannerState?,
    val header: SessionHeaderState,
    /** Paizo's description of the product, above the facts; empty for an adventure known only from a catalog. */
    val summary: String,
    val facts: List<SessionFactState>,
    /** The session's row in the table, which the page's date and track menu draw as the row does. */
    val row: AdventureRowState,
    /** The chronicle sheet below the facts; the store fills it (`CharacterPageScreen`), null until then. */
    val chronicle: ChronicleSheetState? = null
)

/** A repeat's banner (R2.12): why it counts or doesn't, and the one button that changes whether a Replay covers it. */
data class DuplicateBannerState(val text: String, val isReplayed: Boolean) {
    /** "Remove Replay" for a repeat a Replay covers, "Mark Replay Used" for one it doesn't. */
    val actionText: String
        get() = if (isReplayed) DuplicateText.REMOVE_REPLAY else DuplicateText.USE_REPLAY
}

/** The top of the page: the adventure, who ran it and for which character, and when (`SessionHeader`). */
data class SessionHeaderState(
    /** The title with its levels. */
    val title: String,
    /** Null for an unreported session: who ran it is paizo.com's to say, so it is left out, not shown empty. */
    val gameMaster: GameMasterState?,
    /** "To: Sample Hero". */
    val recipient: String
)

/** Who ran the session: their initials in a circle, their name and what the credit is. */
data class GameMasterState(val initials: String, val name: String, val credit: String)

/** One fact: its label, its value and a sentence of explanation where the value needs one (`SessionFact`). */
data class SessionFactState(val kind: SessionFactKind, val value: FactValue, val note: String = "")

/** The facts a session's page can have, in the order it shows them. */
enum class SessionFactKind(val label: String) {
    Adventure("Adventure"),
    ChronicleNumber("Chronicle Number"),
    Level("Level"),
    Track("Track"),
    PlayedAs("Played As"),
    Applies("Applies"),
    Xp("XP"),
    Progress("Progress"),
    Reputation("Reputation"),
    Points("Points"),
    Event("Event"),
    Notes("Notes on paizo.com"),
    ReadyToClaim(ClaimText.READY_TO_CLAIM)
}

/** What a fact's value is: a line of text, the track menu, or a line over a short bar. */
sealed interface FactValue {
    data class Line(val text: String) : FactValue

    data class TrackChoice(val track: TrackCellState) : FactValue

    /** The field for the Chronicle's number, which says its own note. */
    data class NumberField(val number: ChronicleNumberState) : FactValue

    /** The "Played As" menu (R2.13). */
    data class PlayedAsChoice(val playedAs: PlayedAsState) : FactValue

    /** The "Applies" menu (R2.13). */
    data class CreditTimingChoice(val timing: CreditTimingState) : FactValue

    /** `fraction` is how far into the level the credit left the character, from 0 to 1. */
    data class Gauge(val text: String, val fraction: Double) : FactValue

    /** The free rewards this session earned, as the list that opens on paizo.com's Boons tab. */
    data class Rewards(val rewards: List<ClaimableReward>) : FactValue
}

internal object SessionDetails {
    const val NO_GAME_MASTER = "No Game Master listed"
    const val GAME_MASTER = "Game Master"
    const val GAME_MASTER_CREDIT = "Game Master \u00B7 GM credit"

    /** `claimable` is what the character may claim; the page lists the rewards this session earned. */
    fun of(
        progress: SessionProgress,
        record: CharacterRecord,
        claimable: List<ClaimableReward> = emptyList()
    ): SessionDetailState {
        val row = AdventureRowState.of(progress, record)
        return SessionDetailState(
            sessionId = progress.id,
            characterId = record.id,
            title = progress.session.adventure.shownTitle,
            unreportedBanner = if (progress.isReported) null else UnreportedText.BANNER,
            duplicate = progress.duplicate?.let {
                DuplicateBannerState(DuplicateText.explanation(it, progress.isReplayed), progress.isReplayed)
            },
            header = header(progress, record.name),
            summary = summary(progress),
            facts = facts(progress, record, row) + readyToClaim(ClaimText.forSession(claimable, progress.id)),
            row = row
        )
    }

    private fun summary(progress: SessionProgress): String {
        val adventure = progress.session.adventure
        return if (adventure.productID.isEmpty()) "" else adventure.summary
    }

    private fun header(progress: SessionProgress, characterName: String): SessionHeaderState {
        val session = progress.session
        val gameMaster = if (session.isReported) {
            GameMasterState(
                initials = BrowserText.initials(session.gameMaster),
                name = session.gameMaster.ifEmpty { NO_GAME_MASTER },
                credit = if (session.isGameMaster) GAME_MASTER_CREDIT else GAME_MASTER
            )
        } else {
            null
        }
        return SessionHeaderState(session.adventure.titleWithLevels, gameMaster, "To: $characterName")
    }

    /** The texts the table's row holds are the row's (`row`), so that no text is worked out twice. */
    private fun facts(
        progress: SessionProgress,
        record: CharacterRecord,
        row: AdventureRowState
    ): List<SessionFactState> {
        val session = progress.session
        val reputation = SessionFactText.reputation(session)
        return listOfNotNull(
            SessionFactState(SessionFactKind.Adventure, FactValue.Line(SessionFactText.adventure(progress))),
            SessionFactState(
                SessionFactKind.ChronicleNumber, FactValue.NumberField(ChronicleNumberState.of(progress, record))
            ),
            SessionFactState(SessionFactKind.Level, FactValue.Line(SessionFactText.level(progress)), row.level.help),
            SessionFactState(SessionFactKind.Track, FactValue.TrackChoice(row.track), row.track.help),
            playedAs(progress),
            applies(progress),
            SessionFactState(SessionFactKind.Xp, FactValue.Line(SessionFactText.xp(progress)), row.xp.help),
            SessionFactState(SessionFactKind.Progress, gauge(progress, record, row)),
            fact(SessionFactKind.Reputation, reputation, reputation.isNotEmpty()),
            fact(SessionFactKind.Points, SessionFactText.points(session.points), session.isReported),
            fact(SessionFactKind.Event, SessionFactText.event(session), session.isReported),
            fact(SessionFactKind.Notes, session.notes, session.notes.isNotEmpty())
        )
    }

    /** "Played As", for a session with pregens to choose from; none for any other. */
    private fun playedAs(progress: SessionProgress): SessionFactState? =
        PlayedAsState.of(progress)?.let { SessionFactState(SessionFactKind.PlayedAs, FactValue.PlayedAsChoice(it)) }

    /** "Applies", for a credit below the level it waits for (`CreditTimingMenu.offers`); none for any other. */
    private fun applies(progress: SessionProgress): SessionFactState? =
        CreditTimingState.of(progress)?.let {
            SessionFactState(SessionFactKind.Applies, FactValue.CreditTimingChoice(it))
        }

    /** The Swift's last fact, "Ready to Claim", with the rewards this session earned; none when it earned none. */
    private fun readyToClaim(rewards: List<ClaimableReward>): List<SessionFactState> =
        if (rewards.isEmpty()) {
            emptyList()
        } else {
            listOf(SessionFactState(SessionFactKind.ReadyToClaim, FactValue.Rewards(rewards)))
        }

    private fun gauge(progress: SessionProgress, record: CharacterRecord, row: AdventureRowState): FactValue {
        if (!row.progress.isApplied) return FactValue.Line(ProgressCellState.NOT_APPLIED)
        val text = SessionFactText.progress(progress, record.level.xpPerLevel)
        return FactValue.Gauge(text, row.progress.fraction)
    }

    private fun fact(kind: SessionFactKind, text: String, isShown: Boolean): SessionFactState? =
        if (isShown) SessionFactState(kind, FactValue.Line(text)) else null
}
