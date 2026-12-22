package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureCatalog
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureFinder
import io.github.scooper4711.chroniclekeeper.record.catalog.Candidate
import io.github.scooper4711.chroniclekeeper.record.catalog.Eligibility
import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster

/** What the player is asking for. */
data class FinderQuestion(val text: String = "", val campaign: Campaign? = null)

/** One choice of the campaign filter: a campaign, or "All" for none (`campaign` null). */
data class CampaignChoice(val campaign: Campaign?, val label: String)

/** An adventure's row (`AdventureEntryRow`): its title, campaign and levels. */
data class AdventureEntryRowState(
    /** `AdventureEntry.id`, which names the adventure when the player picks it. */
    val id: String,
    val title: String,
    /** "PFS2 · Scenario · Levels 3–6 · Repeatable". */
    val details: String,
    /** The letters of the badge that stands in for the cover, which Android doesn't fetch yet. */
    val initials: String
) {
    companion object {
        fun of(entry: AdventureEntry) = AdventureEntryRowState(
            id = entry.id,
            title = entry.shownTitle,
            details = details(entry),
            // The number and its colon leave no letter of the name behind.
            initials = BrowserText.initials(entry.title.substringAfter(": ", entry.title))
        )

        /** `AdventureEntryText.details`. */
        private fun details(entry: AdventureEntry): String {
            val parts = mutableListOf(entry.campaign.shortName)
            if (entry.kind != AdventureKind.Other) {
                parts += entry.kind.displayName
            }
            parts += entry.levelRange?.displayText ?: "Levels unknown"
            if (entry.isRepeatable) parts += "Repeatable"
            return parts.joinToString(" · ")
        }
    }
}

/** A character in the list of who can play (`CandidateList`) and why not, when they can't. */
data class CandidateRowState(val character: CharacterRowState, private val eligibility: Eligibility) {
    val canPlay: Boolean
        get() = eligibility.isEligible

    /** Why a character can't play: "played Apr 25, 2025", "level 9, range Levels 1–4"; empty when they can. */
    fun reason(formats: DayFormats): String = when (val why = eligibility) {
        Eligibility.Eligible -> ""
        is Eligibility.AlreadyPlayed -> played(why, formats)
        is Eligibility.OutsideLevels -> "level ${why.level}, range ${why.range.displayText}"
    }

    /** "played about Sep 26, 2024" when paizo.com gave no date and it's the last day of the session's convention. */
    private fun played(why: Eligibility.AlreadyPlayed, formats: DayFormats): String {
        if (why.date.day == null) return "already played"
        val day = SessionDateText.day(why.date, formats)
        return (if (why.date.isInferred) "played about " else "played ") + day
    }

    companion object {
        fun of(candidate: Candidate) =
            CandidateRowState(CharacterRowState.of(candidate.character, emptyList()), candidate.eligibility)
    }
}

/** The adventure the player picked, and the characters who can play it, then the rest. */
data class ChosenAdventureState(
    val adventure: AdventureEntryRowState,
    val canPlay: List<CandidateRowState>,
    val cannotPlay: List<CandidateRowState>
)

/** The finder's empty state when nothing was searched for: its title and what it says. */
data class EmptyFinder(val title: String, val description: String) {
    companion object {
        /**
         * The Swift adds "Type a code or title to search the published adventures.": they aren't searched on
         * Android yet (`NOTE_FOR_NO_TEXT`), so it says only what the list will hold.
         */
        val NOTHING_YET = EmptyFinder("No Adventures Yet", "The adventures your characters played show here.")
    }
}

/** "Who can play...?" (`AdventureFinderView`): the question, the adventures that match and the one picked. */
data class AdventureFinderState(
    val isOpen: Boolean = false,
    val question: FinderQuestion = FinderQuestion(),
    /** The campaigns to narrow the list to; none unless the player has characters in several. */
    val campaigns: List<CampaignChoice> = emptyList(),
    val matches: List<AdventureEntryRowState> = emptyList(),
    val chosen: ChosenAdventureState? = null
) {
    /** The title: the picked adventure's, else the finder's own. */
    val title: String
        get() = chosen?.adventure?.title ?: TITLE

    /** What the list holds, when that isn't simply every match; nothing when there is no list (`nothingYet`). */
    val note: String
        get() = if (question.text.isBlank() && matches.isNotEmpty()) NOTE_FOR_NO_TEXT else ""

    /**
     * What an empty list says: with nothing typed, that there are no adventures yet, since "No Results" would answer
     * a search nobody made (the Swift's #148); otherwise null, and the list says nothing matches what was typed.
     */
    val nothingYet: EmptyFinder?
        get() = if (matches.isEmpty() && question.text.isBlank()) EmptyFinder.NOTHING_YET else null

    companion object {
        const val TITLE = "Who Can Play…?"
        const val TEXT_PROMPT = "Code or title, such as 6-04 or Carnival"
        const val ALL_CAMPAIGNS = "All"

        /**
         * The Swift adds "Type a code or title to search every published adventure on Warhorn.": the published
         * adventures aren't searched on Android yet, so the note says only what the list holds.
         */
        const val NOTE_FOR_NO_TEXT = "These are the adventures in your sessions."

        /** The finder as `question` and the picked adventure (`chosenId`, an `AdventureEntry.id`) show it. */
        fun of(
            roster: CharacterRoster,
            covers: Map<String, String>,
            question: FinderQuestion,
            chosenId: String?
        ): AdventureFinderState {
            val catalog = AdventureCatalog(roster, covers)
            return AdventureFinderState(
                isOpen = true,
                question = question,
                campaigns = campaignChoices(roster),
                matches = catalog.search(question.text, question.campaign).map(AdventureEntryRowState::of),
                chosen = catalog.entries.firstOrNull { it.id == chosenId }?.let { chosenOf(it, roster) }
            )
        }

        private fun chosenOf(entry: AdventureEntry, roster: CharacterRoster): ChosenAdventureState {
            val candidates = AdventureFinder.candidates(entry, roster).map(CandidateRowState::of)
            return ChosenAdventureState(
                AdventureEntryRowState.of(entry),
                candidates.filter { it.canPlay },
                candidates.filter { !it.canPlay }
            )
        }

        private fun campaignChoices(roster: CharacterRoster): List<CampaignChoice> {
            if (roster.campaigns.size <= 1) return emptyList()
            return listOf(CampaignChoice(null, ALL_CAMPAIGNS)) +
                roster.campaigns.map { CampaignChoice(it, it.shortName) }
        }
    }
}
