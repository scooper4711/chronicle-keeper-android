package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * "Who can play...?" (`AdventureFinderView`): a search over the adventures the account's characters have played, and
 * for the one picked, which characters can still play it. It is the browser's, so its question and its picked
 * adventure outlive a rotation; each opening starts afresh, as the Swift's sheet does. The list is made again
 * whenever the roster or the covers change.
 *
 * Left out: the published adventures Warhorn finds for the same question (`AdventureSearching`), which no screen asks
 * for yet.
 *
 * `select` shows a character in the browser: choosing a candidate does that, then closes the finder.
 */
class AdventureFinderScreen internal constructor(session: SessionLane, private val select: (String?) -> Unit) {
    private val isOpen = MutableStateFlow(false)
    private val question = MutableStateFlow(FinderQuestion())
    private val chosenId = MutableStateFlow<String?>(null)

    private val mutableState = MutableStateFlow(AdventureFinderState())

    /** What the finder shows; it shows only while `isOpen`. */
    val state: StateFlow<AdventureFinderState> = mutableState.asStateFlow()

    init {
        session.show(mutableState) { made -> made.store.followLatest(::stateOf) }
    }

    /** Opens the finder with an empty question. */
    fun open() {
        question.value = FinderQuestion()
        chosenId.value = null
        isOpen.value = true
    }

    /** "Done". */
    fun close() {
        isOpen.value = false
    }

    fun setText(text: String) {
        question.value = question.value.copy(text = text)
    }

    /** Narrows the list to a campaign, or lifts the filter (`null`: "All"). */
    fun setCampaign(campaign: Campaign?) {
        question.value = question.value.copy(campaign = campaign)
    }

    /** The player picked an adventure from the list (`AdventureEntry.id`). */
    fun choose(adventureId: String) {
        chosenId.value = adventureId
    }

    /** "Other Adventures": back to the list. */
    fun chooseOther() {
        chosenId.value = null
    }

    /** The player picked a character who can play the adventure: shows them in the browser and closes the finder. */
    fun choose(candidate: CandidateRowState) {
        select(candidate.character.id)
        close()
    }

    private fun stateOf(store: CharacterStore): Flow<AdventureFinderState> =
        combine(store.roster, store.covers, question, chosenId, isOpen) { roster, covers, asked, picked, isShown ->
            if (isShown) AdventureFinderState.of(roster, covers, asked, picked) else AdventureFinderState()
        }
}
