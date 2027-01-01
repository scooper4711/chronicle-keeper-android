package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading

/**
 * What the user keeps for a chronicle sheet's session, lifted out of a character's settings to be filed under
 * another session (R1.15): what was read, the gold it gave, the income earned after it (R5.14), the correction to
 * its track or XP, whether a Replay covers it (R2.12), the pregen it was played as and when its credit applies
 * (R2.13), and its Chronicle number (#308 there). A session paizo.com moved to another character (#55) may have gold
 * and no sheet.
 */
data class SheetTransfer(
    val reading: SheetReading? = null,
    val earned: Long? = null,
    val correction: SessionOverride? = null,
    val replay: Boolean? = null,
    val earnedIncome: Long? = null,
    val pregenLevel: Int? = null,
    val creditTiming: String? = null,
    val chronicleNumber: Int? = null
)

/**
 * The settings without what was taken out, and the transfer; null when nothing was filed there. The Swift's
 * `takeSheet` and `takeSession` are `mutating` and return the transfer: here they return both. `takeSession` can
 * change the settings (it drops corrections filed under the key plus a character name) and still find nothing.
 */
data class SheetTaken(val settings: CharacterSettings, val transfer: SheetTransfer?)

/**
 * Takes out everything filed under an unreported sheet's key; no transfer when no sheet is filed there. Purchases
 * stay where they are: `CharacterWealth.movePurchases` takes them along, or the ledger lists them last.
 */
fun CharacterSettings.takeSheet(key: String): SheetTaken {
    val reading = wealth.sheetReadings[key] ?: return SheetTaken(this, null)
    val transfer = SheetTransfer(
        reading, wealth.earned[key], overrides[key], wealth.replays[key], wealth.earnedIncome[key],
        wealth.pregenLevels[key], wealth.creditTimings[key], wealth.chronicleNumbers[key]
    )
    return SheetTaken(copy(overrides = overrides - key, wealth = wealth.without(key)), transfer)
}

/**
 * Takes out everything filed under a reported session's key, sheet or not, for a session paizo.com moved to another
 * character (#55); no transfer when nothing is filed there. The correction goes under both its names
 * (`withOverride`), so both leave.
 */
fun CharacterSettings.takeSession(key: String): SheetTaken {
    val correction = overrides[key]
    val transfer = SheetTransfer(
        wealth.sheetReadings[key], wealth.earned[key], correction, wealth.replays[key], wealth.earnedIncome[key],
        wealth.pregenLevels[key], wealth.creditTimings[key], wealth.chronicleNumbers[key]
    )
    val kept = overrides.filterKeys { it != key && !it.startsWith("$key#") }
    val found = transfer.takeUnless { it == SheetTransfer() }
    return SheetTaken(copy(overrides = kept, wealth = wealth.without(key)), found)
}

/**
 * The ledger without what a transfer takes out for a key: its sheet, gold, income, Replay, pregen, credit timing and
 * Chronicle number.
 */
private fun CharacterWealth.without(key: String): CharacterWealth = copy(
    sheetReadings = sheetReadings - key, earned = earned - key, replays = replays - key,
    earnedIncome = earnedIncome - key, pregenLevels = pregenLevels - key, creditTimings = creditTimings - key,
    chronicleNumbers = chronicleNumbers - key
)

/**
 * The reported sessions' keys the user kept something for: a sheet, gold, income, a correction, a Replay, a
 * pregen, a credit timing or a Chronicle number.
 */
val CharacterSettings.reportedSessionKeys: Set<String>
    get() {
        val keys = wealth.sheetReadings.keys + wealth.earned.keys + overrides.keys + wealth.replays.keys +
            wealth.earnedIncome.keys + wealth.pregenLevels.keys + wealth.creditTimings.keys +
            wealth.chronicleNumbers.keys
        return keys.filter { UnreportedSheet.idOfKey(it) == null }.toSet()
    }

/**
 * Files a sheet under a reported session. What the session has of its own stays: gold and income the user typed for
 * it and a correction they made to it, which the sheet's warnings then compare with (R1.12).
 */
fun CharacterSettings.file(transfer: SheetTransfer, session: PlayedSession): CharacterSettings {
    val key = session.keyWithinCharacter
    var filed = wealth
    transfer.reading?.let { reading ->
        // paizo.com says what the adventure is and when it was played from here on.
        val own = reading.copy(title = null, levels = null, playedOn = null, addedAt = null)
        filed = filed.copy(sheetReadings = filed.sheetReadings + (key to own))
    }
    filed = filed.copy(
        earned = filed.earned.keepingOwn(key, transfer.earned),
        earnedIncome = filed.earnedIncome.keepingOwn(key, transfer.earnedIncome),
        replays = filed.replays.keepingOwn(key, transfer.replay),
        pregenLevels = filed.pregenLevels.keepingOwn(key, transfer.pregenLevel),
        creditTimings = filed.creditTimings.keepingOwn(key, transfer.creditTiming),
        chronicleNumbers = filed.chronicleNumbers.keepingOwn(key, transfer.chronicleNumber),
    )
    val result = copy(wealth = filed)
    val correction = transfer.correction
    if (result.overrideFor(session) == null && correction != null) return result.withOverride(correction, session)
    return result
}

/**
 * The map with `value` under `key`, unless the key has a value of its own or `value` is null: the Swift's
 * `if map[key] == nil { map[key] = value }`.
 */
private fun <V : Any> Map<String, V>.keepingOwn(key: String, value: V?): Map<String, V> =
    if (this[key] != null || value == null) this else this + (key to value)

/**
 * Gives an unreported sheet of this character to one of its reported sessions, with the purchases bought and sold
 * after it. `pendingFile` is where the PDF was filed, for the file to follow. The same settings when no sheet is
 * filed under the key.
 */
fun CharacterSettings.adopt(key: String, session: PlayedSession, pendingFile: String): CharacterSettings {
    val taken = takeSheet(key)
    val found = taken.transfer ?: return this
    val transfer = found.copy(reading = found.reading?.copy(pendingFile = pendingFile))
    val filed = taken.settings.file(transfer, session)
    return filed.copy(wealth = filed.wealth.movePurchases(key, session.keyWithinCharacter))
}

/** Places the purchases bought or sold after one adventure after another. */
fun CharacterWealth.movePurchases(from: String, to: String): CharacterWealth = copy(
    purchases = purchases.mapValues { (_, purchase) ->
        purchase.movedTo(
            boughtAfter = if (purchase.boughtAfter == from) to else purchase.boughtAfter,
            soldAfter = if (purchase.soldAfter == from) to else purchase.soldAfter
        )
    }
)

/** How many purchases were bought or sold after an adventure. */
fun CharacterWealth.purchaseCount(after: String): Int =
    purchases.values.count { it.boughtAfter == after || it.soldAfter == after }

/**
 * Points the purchases linked to one Chronicle Sheet at another (R5.10), as when a sheet's session arrives and the
 * sheet is filed under it.
 */
fun CharacterWealth.relink(from: String, to: AccessLink): CharacterWealth = copy(
    purchases = purchases.mapValues { (_, purchase) ->
        if (purchase.isLinked(from)) purchase.linked(to) else purchase
    }
)

/** Whether a purchase is linked to this Chronicle Sheet. */
fun CharacterWealth.hasLink(to: String): Boolean = purchases.values.any { it.isLinked(to) }

/** Whether the purchase is linked to the Chronicle Sheet with this ID (`AccessLink.chronicleID`). */
internal fun Purchase.isLinked(sourceID: String): Boolean =
    accessLink?.kind == AccessLink.Kind.Chronicle && accessLink.sourceID == sourceID
