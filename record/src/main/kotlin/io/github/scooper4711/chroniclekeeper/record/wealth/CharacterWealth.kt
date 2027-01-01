package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.SortedMapSerializer
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * A character's ledger as the user entered it (R5): the starting funds when they changed them, the gold each
 * adventure gave, and the purchases. The maps are saved with their keys in order.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class CharacterWealth(
    /** The starting funds in copper when the user changed them; null means the campaign's amount (R5.1). */
    val startingFunds: Long? = null,
    /**
     * Gold entered per adventure, in copper, keyed by `PlayedSession.keyWithinCharacter`. A missing key is an
     * empty field, which counts as nothing (R5.2).
     */
    @Serializable(with = SortedMapSerializer::class)
    val earned: Map<String, Long> = emptyMap(),
    @Serializable(with = SortedMapSerializer::class)
    val purchases: Map<String, Purchase> = emptyMap(),
    /**
     * What was read from each adventure's chronicle sheet (R1.10), keyed like `earned`. It isn't money, but it is
     * kept here because the ledger's file is the user's data that every version leaves whole (design.md, "The
     * ledger's storage").
     */
    @Serializable(with = SortedMapSerializer::class)
    val sheetReadings: Map<String, SheetReading> = emptyMap(),
    /**
     * The repeats (R2.12) the user covered with a Replay, keyed like `earned`: each then counts normally. A Replay
     * is the user's own record, as paizo.com shows Replays only as a count, so it is kept with the ledger.
     */
    @Serializable(with = SortedMapSerializer::class)
    val replays: Map<String, Boolean> = emptyMap(),
    /**
     * Income earned after each adventure and not on its chronicle sheet (R5.14), in copper, keyed like `earned`.
     * The sheet's own Earn Income box is part of `earned` (R5.2). Unlike the maps above, it is left out while empty,
     * so a ledger without income is saved as before instead of gaining the key at its next save.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = SortedMapSerializer::class)
    val earnedIncome: Map<String, Long> = emptyMap(),
    /**
     * The level of the pregen each adventure was played as (R2.13), keyed like `earned`; none means the character
     * itself. A credit rule's input, not money, kept here for the Swift's reason: an older version there rewrites the
     * settings without the fields it doesn't know, while the ledger's JSON keeps them whole. Left out while empty,
     * like `earnedIncome`.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = SortedMapSerializer::class)
    val pregenLevels: Map<String, Int> = emptyMap(),
    /**
     * When the player chose to apply a credit given to a 1st-level character below its adventure's range (R2.13): a
     * `CreditTiming`'s raw value, keyed like `earned`. Kept as text, so a value a later version adds stays in the
     * file; read it through `creditTiming(key)`. A choice stays even when it equals the default. Left out while
     * empty, like `earnedIncome`.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = SortedMapSerializer::class)
    val creditTimings: Map<String, String> = emptyMap(),
    /**
     * The Chronicle numbers the player typed (#308 there), keyed like `earned`. A number the app only counts is never
     * saved: a session reported late would make it wrong. Left out while empty, like `earnedIncome`.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = TypedNumbersSerializer::class)
    val chronicleNumbers: Map<String, Int> = emptyMap()
) {
    val isEmpty: Boolean
        get() = this == CharacterWealth()

    fun add(purchase: Purchase): CharacterWealth = copy(purchases = purchases + (purchase.id to purchase))

    fun remove(id: String): CharacterWealth = copy(purchases = purchases - id)

    /** Moves a purchase to after another adventure (R5.5). A purchase moved past its own sale takes the sale along. */
    fun move(id: String, to: String, order: LedgerOrder): CharacterWealth = changing(id) { purchase ->
        purchase.movedTo(to, purchase.soldAfter?.let { order.later(to, it) })
    }

    /**
     * Sells a purchase after an adventure, or moves its sale there. A sale is never placed before its purchase:
     * one asked for earlier lands with the purchase (R5.4, R5.5).
     */
    fun sell(id: String, after: String, order: LedgerOrder): CharacterWealth = changing(id) { purchase ->
        purchase.soldAt(order.later(purchase.boughtAfter, after))
    }

    fun undoSale(of: String): CharacterWealth = changing(of) { it.unsold() }

    /** Says that a boon or Chronicle Sheet makes a purchase legal (R5.10), in place of any it was linked to. */
    fun link(id: String, to: AccessLink): CharacterWealth = changing(id) { it.linked(to) }

    fun unlink(id: String): CharacterWealth = changing(id) { it.unlinked() }

    /** This ledger with one purchase changed; the same ledger when no purchase has the ID. */
    private fun changing(id: String, change: (Purchase) -> Purchase): CharacterWealth {
        val purchase = purchases[id] ?: return this
        return copy(purchases = purchases + (id to change(purchase)))
    }
}
