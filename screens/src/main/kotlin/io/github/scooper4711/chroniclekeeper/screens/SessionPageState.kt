package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet

/** What the detail pane shows in place of the character's page while a session is open (`SessionDetailView`). */
sealed interface SessionPageState {
    /** The session, with everything the page says of it. */
    data class Details(val session: SessionDetailState) : SessionPageState

    /** `ContentUnavailableView`: paizo.com no longer lists the session for the character. */
    data object NotFound : SessionPageState {
        const val TITLE = "Session Not Found"
        const val DESCRIPTION = "paizo.com no longer lists this session for this character."
    }

    /**
     * An unreported sheet that was deleted, or that went to its session: the page closes itself and the character's
     * shows again. The screen never shows this one; it acts on it.
     */
    data object Closed : SessionPageState

    companion object {
        /**
         * The page of session `sessionId` of character `characterId`, as the roster has them now, with the rewards
         * the character may claim (four parameters: the roster, the page's two keys and what is waiting).
         */
        fun of(
            roster: CharacterRoster,
            characterId: String,
            sessionId: String,
            claimable: List<ClaimableReward> = emptyList()
        ): SessionPageState {
            val record = roster.characters.firstOrNull { it.id == characterId }
            val progress = record?.sessions?.firstOrNull { it.id == sessionId }
            return when {
                record != null && progress != null -> Details(SessionDetails.of(progress, record, claimable))
                UnreportedSheet.idOfKey(sessionId) != null -> Closed
                else -> NotFound
            }
        }
    }
}
