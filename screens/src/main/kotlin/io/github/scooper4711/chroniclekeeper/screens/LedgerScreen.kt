package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.clearWarning
import io.github.scooper4711.chroniclekeeper.record.store.link
import io.github.scooper4711.chroniclekeeper.record.store.unlink
import io.github.scooper4711.chroniclekeeper.record.store.useSheetAmount
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerOrder
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger
import io.github.scooper4711.chroniclekeeper.record.wealth.sell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Which purchase of a character's ledger the user is editing in place, or to which group they are adding one. */
sealed interface LedgerEditing {
    data object None : LedgerEditing

    /** The purchase `purchaseId` of the character `characterId` is open in the editor. */
    data class Editing(val characterId: String, val purchaseId: String) : LedgerEditing

    /** A new purchase, made after the group `groupId` of the character `characterId`, is open in the editor. */
    data class Adding(val characterId: String, val groupId: String) : LedgerEditing
}

/** The open Sell Inventory list: whose it is, the group it sells after, and the purchases ticked, in that order. */
data class LedgerSelling(val characterId: String, val groupId: String, val chosen: List<String> = emptyList())

/**
 * What the user does on a character's ledger (`LedgerGroupView`, `WealthRows`, `PurchaseLine`): editing a row in
 * place or adding to a group, and every change to the ledger: the menus move, sell, unlink and remove (the Swift also
 * drags), a money field's amount is kept, a sheet's gold is taken or its warning cleared. Every change goes through
 * the store's lane and runs only when the store shown has the character: a change that arrives after the demo ended
 * must not reach the user's own store (see `CharacterPageScreen.actOn`).
 */
class LedgerScreen internal constructor(private val session: SessionLane) {
    private val mutableEditing = MutableStateFlow<LedgerEditing>(LedgerEditing.None)

    /** What is open in the purchase editor; it is the screen's, so it outlives a rotation. */
    val editing: StateFlow<LedgerEditing> = mutableEditing.asStateFlow()

    private val mutableSelling = MutableStateFlow<LedgerSelling?>(null)

    /** The open Sell Inventory list, if any; the screen's too, so a rotation that changes the panes keeps it (#118). */
    val selling: StateFlow<LedgerSelling?> = mutableSelling.asStateFlow()

    /** The picker that links a purchase to a boon or Chronicle Sheet. */
    val linkPicker = LinkPickerScreen(session, ::link)

    // The editor

    /** Opens the purchase in the editor, in place of its row. */
    fun edit(characterId: String, purchaseId: String) {
        mutableEditing.value = LedgerEditing.Editing(characterId, purchaseId)
    }

    /** Opens the editor for a new purchase, made after the group with this key. */
    fun add(characterId: String, groupId: String) {
        mutableEditing.value = LedgerEditing.Adding(characterId, groupId)
    }

    fun close() {
        mutableEditing.value = LedgerEditing.None
    }

    /** Keeps what the editor made, whether it is a new purchase or one edited, and closes the editor. */
    fun save(characterId: String, purchase: Purchase) {
        change(characterId) { wealth, _ -> wealth.add(purchase) }
        close()
    }

    // The rows' menus

    fun move(characterId: String, purchaseId: String, to: String) =
        change(characterId) { wealth, order -> wealth.move(purchaseId, to, order) }

    fun sell(characterId: String, purchaseId: String, after: String) =
        change(characterId) { wealth, order -> wealth.sell(purchaseId, after, order) }

    /**
     * Sell Inventory (R5.15): sells what was ticked after the adventure with this key, in one change. One sold by now
     * stays where it was sold.
     */
    fun sell(characterId: String, purchaseIds: List<String>, after: String) =
        change(characterId) { wealth, order -> wealth.sell(purchaseIds, after, order) }

    /** Opens the Sell Inventory list of the group with this key, with nothing ticked. */
    fun openSale(characterId: String, groupId: String) {
        mutableSelling.value = LedgerSelling(characterId, groupId)
    }

    /** Ticks a purchase of the open list, or takes its tick away. */
    fun choose(purchaseId: String, isChosen: Boolean) = mutableSelling.update { open ->
        open?.copy(chosen = if (isChosen) open.chosen + purchaseId else open.chosen - purchaseId)
    }

    fun closeSale() {
        mutableSelling.value = null
    }

    fun undoSale(characterId: String, purchaseId: String) =
        change(characterId) { wealth, _ -> wealth.undoSale(purchaseId) }

    fun remove(characterId: String, purchaseId: String) =
        change(characterId) { wealth, _ -> wealth.remove(purchaseId) }

    fun unlink(characterId: String, purchaseId: String) = actOn(characterId) { store ->
        store.unlink(purchaseId, characterId)
    }

    // The gold fields and the sheet's gold

    /** The amount typed in a money field; null for an emptied one (the campaign's amount, or nothing earned). */
    fun commit(characterId: String, target: MoneyTarget, amount: Long?) = change(characterId) { wealth, _ ->
        when (target) {
            MoneyTarget.StartingFunds -> wealth.copy(startingFunds = amount)
            is MoneyTarget.Earned -> wealth.copy(earned = keyed(wealth.earned, target.key, amount))
            is MoneyTarget.EarnedIncome -> wealth.copy(earnedIncome = keyed(wealth.earnedIncome, target.key, amount))
        }
    }

    /** "Use the Sheet's Amount": the gold of the adventure with this key becomes what its chronicle sheet gave. */
    fun useSheetAmount(characterId: String, sessionKey: String) = actOn(characterId) { store ->
        sessionOf(store, characterId, sessionKey)?.let { store.useSheetAmount(it, characterId) }
    }

    /** "Clear Warning": the user is satisfied with the sheet's warning, which has this ID. */
    fun clearWarning(characterId: String, sessionKey: String, warningId: String) = actOn(characterId) { store ->
        sessionOf(store, characterId, sessionKey)?.let { store.clearWarning(warningId, it, characterId) }
    }

    /**
     * The Swift's `context.change`: edits the character's ledger, with the order of its groups as the store has them
     * now. Nothing changes where the store shown has no such character.
     */
    private fun change(characterId: String, edit: (CharacterWealth, LedgerOrder) -> CharacterWealth) =
        session.act { made ->
            val store = made.store.value
            val record = store.roster.value.characters.firstOrNull { it.id == characterId } ?: return@act
            val order = WealthLedger(record).order
            store.update(characterId) { it.copy(wealth = edit(it.wealth, order)) }
        }

    /** Links a purchase to a boon or Chronicle Sheet; a boon leaves any purchase it covered (`CharacterStore.link`). */
    private fun link(characterId: String, purchaseId: String, to: AccessLink) =
        actOn(characterId) { store -> store.link(purchaseId, characterId, to) }

    /** Swift's `wealth.earned[key] = amount`: nil removes the key. */
    private fun keyed(amounts: Map<String, Long>, key: String, amount: Long?): Map<String, Long> =
        if (amount == null) amounts - key else amounts + (key to amount)

    private fun actOn(characterId: String, work: (CharacterStore) -> Unit) = session.act { made ->
        val store = made.store.value
        if (store.roster.value.characters.any { it.id == characterId }) work(store)
    }

    private fun sessionOf(store: CharacterStore, characterId: String, key: String) =
        store.roster.value.characters.firstOrNull { it.id == characterId }
            ?.sessions?.firstOrNull { it.session.keyWithinCharacter == key }?.session
}
