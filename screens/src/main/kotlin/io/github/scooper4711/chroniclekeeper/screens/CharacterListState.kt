package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterSort
import io.github.scooper4711.chroniclekeeper.record.roster.sections

/** The list's choices and its search text: what the sidebar shows of a roster (R3.10). */
data class ListView(val choices: ListChoices = ListChoices(), val searchText: String = "") {
    /** The sidebar of `roster`; `claimable` is the free rewards each character may claim, by number. */
    fun sidebar(
        roster: CharacterRoster,
        claimable: Map<String, List<ClaimableReward>>,
        selected: String?
    ): SidebarState {
        val sections = roster.sections(choices.sort, choices.filter(searchText)).map { section ->
            val rows = section.characters.map { CharacterRowState.of(it, claimable[it.id].orEmpty()) }
            CampaignSection(section.campaign, section.campaign.displayName, rows)
        }
        return SidebarState(
            sections = sections,
            unmatched = SidebarState.unmatchedLines(roster),
            selected = selected,
            searchText = searchText,
            menu = menu(roster.campaigns),
            note = note(isEmpty = sections.isEmpty(), hasCharacters = roster.characters.isNotEmpty())
        )
    }

    private fun menu(games: List<Campaign>) = ListMenuState(
        sort = choices.sort,
        games = gameChoices(games),
        lowest = choices.ends.lowest,
        highest = choices.ends.highest,
        isNarrowing = choices.isNarrowing
    )

    /** One game has nothing to choose between, as in the Swift. */
    private fun gameChoices(games: List<Campaign>): List<GameChoice> =
        if (games.size < 2) emptyList() else games.map { GameChoice(it, it.displayName, choices.filter("").shows(it)) }

    private fun note(isEmpty: Boolean, hasCharacters: Boolean): ListNote = when {
        isEmpty && hasCharacters -> ListNote.NoMatches
        !isEmpty && choices.isNarrowing -> ListNote.SomeHidden
        else -> ListNote.None
    }
}

/** The list's sort and filter menu (`CharacterListMenu`). */
data class ListMenuState(
    val sort: CharacterSort = CharacterSort.Number,
    /** Empty while the account has one game. */
    val games: List<GameChoice> = emptyList(),
    /** Each end 0 when open ("Any"). */
    val lowest: Int = 0,
    val highest: Int = 0,
    /** A game is hidden or the levels are limited: the menu's icon is marked, and it offers "Show All Characters". */
    val isNarrowing: Boolean = false
)

data class GameChoice(val campaign: Campaign, val name: String, val isShown: Boolean)

/** What the list says about characters it doesn't show, each with "Show All Characters". */
enum class ListNote {
    None,

    /** Under the list, while a game is hidden or the levels are limited (`HiddenCharactersNote`). */
    SomeHidden,

    /** In place of the list, when the search and the filters leave no character (`NoMatchingCharacters`). */
    NoMatches
}
