package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import java.time.Instant

/**
 * The sidebar (`CharacterSidebar`): the characters the list's choices and search show, grouped by campaign, and what
 * matched no character. `ListView.sidebar` makes it.
 */
data class SidebarState(
    /** In the roster's campaign order, each with its characters in the order chosen; a game left empty has none. */
    val sections: List<CampaignSection> = emptyList(),
    /** The lines of the "Not Matched" section, which shows only when there are some. */
    val unmatched: List<String> = emptyList(),
    val selected: String? = null,
    val menu: ListMenuState = ListMenuState(),
    val note: ListNote = ListNote.None
) {
    /** The row of the character with this number, whichever section it is in; null when no section has one. */
    fun row(id: String): CharacterRowState? = sections.asSequence().flatMap { it.rows }.firstOrNull { it.id == id }

    companion object {
        /** What the sidebar shows of `roster` with nothing searched and the choices' defaults. */
        fun of(roster: CharacterRoster, claimable: Map<String, List<ClaimableReward>>, selected: String?) =
            ListView().sidebar(roster, claimable, selected)

        internal fun unmatchedLines(roster: CharacterRoster): List<String> {
            val sessions = roster.unmatchedSessions
            val boonLines = roster.unmatchedBoons.map(BrowserText::unmatchedBoon)
            if (sessions.isEmpty()) return boonLines
            return listOf(BrowserText.unmatchedSessions(sessions.size)) + boonLines
        }
    }
}

/** A campaign's header and its characters. */
data class CampaignSection(val campaign: Campaign, val name: String, val rows: List<CharacterRowState>)

/** A character's row (`CharacterRow`): portrait or initials, name, number and level. */
data class CharacterRowState(
    /** The character number, which the row also shows. */
    val id: String,
    val name: String,
    /** What the portrait shows when the character has no picture. */
    val initials: String,
    val campaign: Campaign,
    /** The picture's file in the portrait store; empty for none. */
    val portraitFileName: String,
    /** "Lv 3 · 4/12 XP". */
    val levelText: String,
    /** The way to the next level, from 0 to 1. */
    val progress: Double,
    /** The level the bar leads to: "Progress to level 4". */
    val nextLevel: Int,
    /** What the sparkle says of the rewards waiting; null when there are none. */
    val claimable: String?,
    /** What the badge says of the sessions paizo.com doesn't list yet; null when there are none. */
    val unreported: String?
) {
    companion object {
        fun of(record: CharacterRecord, claimable: List<ClaimableReward>) = CharacterRowState(
            id = record.id,
            name = record.name,
            initials = BrowserText.initials(record.name),
            campaign = record.campaign,
            portraitFileName = record.settings.portraitFileName,
            levelText = BrowserText.levelLine(record.level),
            progress = record.level.fractionIntoLevel,
            nextLevel = record.level.level + 1,
            claimable = if (claimable.isEmpty()) null else ClaimText.summary(claimable),
            unreported = if (record.unreportedCount > 0) UnreportedText.totalsNote(record.unreportedCount) else null
        )
    }
}

/** What the browser's detail shows: the selected character, or a page that says why there is none (`EmptyPage`). */
sealed interface DetailState {
    data class Character(val id: String) : DetailState

    data class Empty(val message: String) : DetailState

    companion object {
        fun of(roster: CharacterRoster, selected: String?): DetailState {
            val record = roster.characters.firstOrNull { it.id == selected }
            if (record != null) return Character(record.id)
            return Empty(if (roster.characters.isEmpty()) BrowserText.NO_CHARACTERS else BrowserText.PICK_A_CHARACTER)
        }
    }
}

/** The status bar's account of reading paizo.com (`StatusText`), the first that applies in this order. */
sealed interface StatusLine {
    /**
     * A refresh is under way; `fraction` is null while no request is expected yet: a spinner, not a bar. `note` is
     * what the calls wait on, shown instead of "Reading paizo.com…" while there is one, so a slow paizo.com
     * doesn't look like a hung app (#158).
     */
    data class Reading(val answered: Int, val expected: Int, val note: String? = null) : StatusLine {
        val fraction: Double?
            get() = if (expected > 0) minOf(1.0, answered.toDouble() / expected) else null
    }

    /** The last refresh or change failed. */
    data class Failed(val message: String) : StatusLine

    /**
     * paizo.com refused the kept password, and only the user's new one helps: the bar has a button for it, also after
     * a restart, until paizo.com accepts one. Not in the Swift, whose Settings have an Accounts page.
     */
    data class PasswordRefused(val message: String) : StatusLine

    /** "Downloading boons: 3 of 12", or instead what the downloads wait on while there is something (#158). */
    data class DownloadingBoons(val done: Int, val total: Int, val note: String? = null) : StatusLine {
        val fraction: Double
            get() = done.toDouble() / maxOf(total, 1)
    }

    /** The last refresh's moment, which the app module words ("Read 5 minutes ago"). */
    data class Read(val at: Instant) : StatusLine

    /** Nothing to say: the account was never read. */
    data object Quiet : StatusLine

    companion object {
        /** What the bar says of `store`, from its flows as they are now. */
        fun of(store: CharacterStore): StatusLine {
            val error = store.errorMessage.value
            val boons = store.boonDownload.value
            val lastRefresh = store.lastRefresh.value
            return when {
                store.isRefreshing.value -> reading(store)
                error != null -> Failed(error)
                boons != null -> DownloadingBoons(boons.done, boons.total, counts(store)?.note)
                lastRefresh != null -> Read(lastRefresh)
                else -> Quiet
            }
        }

        private fun reading(store: CharacterStore): Reading {
            val count = counts(store)
            return Reading(count?.answered ?: 0, count?.expected ?: 0, count?.note)
        }

        /** The live account's count and note; none in the demo, which has no progress to tell. */
        private fun counts(store: CharacterStore) = store.refreshProgress.value?.state?.value
    }
}

/** The toolbar's buttons: refresh, the Organized Play ID card, and "Who Can Play…". */
data class ToolbarState(
    /** The session's rule: an account is shown and no refresh is under way. */
    val canRefresh: Boolean = false,
    /** A refresh has read the player's ID card. */
    val hasCard: Boolean = false,
    /** An account is shown (the Account menu's rule). */
    val canFindPlayers: Boolean = false
) {
    companion object {
        /** The toolbar of `store`, shown by `session`, from their flows as they are now. */
        fun of(session: AccountSession, store: CharacterStore) = ToolbarState(
            canRefresh = session.canRefresh,
            hasCard = store.cardPDF.value != null,
            canFindPlayers = session.mode.value != AccountSession.Mode.SignedOut
        )
    }
}

/** What the account menu offers besides About and the style: leaving the demo in the demo, otherwise signing out. */
enum class AccountMenuItem {
    SignOut,
    LeaveDemo;

    companion object {
        fun of(mode: AccountSession.Mode): AccountMenuItem =
            if (mode == AccountSession.Mode.Demo) LeaveDemo else SignOut
    }
}
