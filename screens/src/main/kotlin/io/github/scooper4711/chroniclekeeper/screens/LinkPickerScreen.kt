package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkOption
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkOptions
import io.github.scooper4711.chroniclekeeper.record.wealth.summary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/** Which purchase the picker links, and what the user has chosen in it so far. */
data class LinkPicking(
    val characterId: String,
    val purchaseId: String,
    val kind: AccessLink.Kind = AccessLink.Kind.Boon,
    val search: String = "",
    /** A boon linked already, while the user is asked whether to move it. */
    val taken: AccessLinkOption? = null
)

/**
 * Chooses the boon or the Chronicle Sheet that makes a purchase legal (`AccessLinkPicker`, R5.10): those of the buyer
 * first, then of the other characters in the same campaign. A boon that covers another purchase is dimmed, and
 * choosing it asks before the link moves. `link` keeps the choice (`LedgerScreen`'s, through the store's lane).
 */
class LinkPickerScreen internal constructor(
    session: SessionLane,
    private val link: (characterId: String, purchaseId: String, to: AccessLink) -> Unit
) {
    private val picking = MutableStateFlow<LinkPicking?>(null)
    private val mutableState = MutableStateFlow<LinkPickerState?>(null)

    /** What the picker shows; null while it is closed or its purchase is gone. */
    val state: StateFlow<LinkPickerState?> = mutableState.asStateFlow()

    init {
        session.show(mutableState) { made -> made.store.followLatest(::stateOf) }
    }

    fun open(characterId: String, purchaseId: String) {
        picking.value = LinkPicking(characterId, purchaseId)
    }

    fun close() {
        picking.value = null
    }

    fun setKind(kind: AccessLink.Kind) = update { it.copy(kind = kind) }

    fun setSearch(text: String) = update { it.copy(search = text) }

    /** A boon linked already asks first; anything else is linked at once and the picker closes. */
    fun pick(option: AccessLinkOption) {
        if (option.isTaken) update { it.copy(taken = option) } else choose(option)
    }

    /** "Move Link": the boon leaves the purchase it covered for this one. */
    fun confirmMove() {
        picking.value?.taken?.let(::choose)
    }

    /** "Cancel" in the question: back to the list. */
    fun cancelMove() = update { it.copy(taken = null) }

    private fun choose(option: AccessLinkOption) {
        val open = picking.value ?: return
        link(open.characterId, open.purchaseId, option.link)
        close()
    }

    private fun update(change: (LinkPicking) -> LinkPicking) {
        picking.value = picking.value?.let(change)
    }

    private fun stateOf(store: CharacterStore): Flow<LinkPickerState?> =
        combine(store.roster, picking) { roster, open -> open?.let { LinkPickerState.of(roster, it) } }
}

/** The picker as it is drawn. */
data class LinkPickerState(
    val picking: LinkPicking,
    /** "Link Longsword". */
    val title: String,
    val note: String,
    val groups: List<AccessLinkGroupRows>,
    /** Said where nothing is listed; null while something is. */
    val emptyText: String?,
    /** The question before a boon moves; null while none is asked. */
    val moveQuestion: String?
) {
    companion object {
        /** The picker for `picking`; null where the buyer or the purchase is no longer in the roster. */
        fun of(roster: CharacterRoster, picking: LinkPicking): LinkPickerState? {
            val buyer = roster.characters.firstOrNull { it.id == picking.characterId } ?: return null
            val purchase = buyer.settings.wealth.purchases[picking.purchaseId] ?: return null
            val groups = AccessLinkOptions(roster, buyer, picking.kind).groups(picking.search)
            return LinkPickerState(
                picking = picking,
                title = LinkPickerText.title(purchase.name),
                note = LinkPickerText.note(buyer.name),
                groups = groups.map { group ->
                    AccessLinkGroupRows(group.characterName, group.options.map(AccessLinkRow::of))
                },
                emptyText = if (groups.isEmpty()) {
                    LinkPickerText.empty(picking.kind, picking.search, buyer.campaign.displayName)
                } else {
                    null
                },
                moveQuestion = picking.taken?.moveQuestion(purchase)
            )
        }
    }
}

/** One character's boons or Chronicle Sheets in the picker. */
data class AccessLinkGroupRows(val characterName: String, val rows: List<AccessLinkRow>)

/** One boon or Chronicle Sheet, with the purchases it is linked to already. */
data class AccessLinkRow(val option: AccessLinkOption, val uses: String?, val hint: String?) {
    companion object {
        fun of(option: AccessLinkOption) = AccessLinkRow(
            option = option,
            uses = if (option.uses.isEmpty()) null else LinkPickerText.usedFor(option.uses.summary),
            hint = if (option.isTaken) LinkPickerText.TAKEN_HINT else null
        )
    }
}

/** The picker's words, as the Swift's `AccessLinkPicker` has them. */
object LinkPickerText {
    const val BOONS = "Boons"
    const val CHRONICLES = "Chronicle Sheets"
    const val SEARCH = "Search"
    const val CANCEL = "Cancel"
    const val MOVE_TITLE = "Move the Link?"
    const val MOVE = "Move Link"
    const val TAKEN_HINT = "Linked already. Choosing it asks before the link moves."

    fun title(purchaseName: String) = "Link $purchaseName"

    fun note(characterName: String) =
        "Choose what gives $characterName this item. Chronicle Keeper doesn't check that it does: you vouch for it."

    fun usedFor(summary: String) = "used for $summary"

    /** What shows where nothing is listed: nothing matches the search, or the campaign has none. */
    fun empty(kind: AccessLink.Kind, search: String, campaign: String): String {
        val things = if (kind == AccessLink.Kind.Boon) "boons" else "adventures"
        return if (search.isBlank()) {
            "No $things on paizo.com for characters in $campaign."
        } else {
            "No $things match \u201C$search\u201D."
        }
    }
}
