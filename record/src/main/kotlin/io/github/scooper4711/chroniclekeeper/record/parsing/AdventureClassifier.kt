package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.AdventureCode
import io.github.scooper4711.chroniclekeeper.adventures.AdventureKind
import io.github.scooper4711.chroniclekeeper.adventures.AdventureKindReader
import io.github.scooper4711.chroniclekeeper.adventures.AdventureLevels
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference

/**
 * Works out what kind of adventure a session was and which levels it is for, from its title and the product
 * description the session links to.
 *
 * The words themselves are read by `AdventureKindReader`, `AdventureCode` and `AdventureLevels`. A catalog's title,
 * without a description, goes to `AdventureKindReader.kindOfPublished` (Swift's other `kind`).
 */
object AdventureClassifier {
    fun kind(adventure: AdventureReference): AdventureKind =
        AdventureKindReader.kind(adventure.title, adventure.summary)

    /** The levels the adventure's description says it is for, or null when it says none. */
    fun levelRange(adventure: AdventureReference): LevelRange? = AdventureLevels.inText(adventure.summary)

    /** A short code that identifies an adventure across title spellings: "6-04", "Quest 14", "Bounty 19". */
    fun code(adventure: AdventureReference): String? = AdventureCode.inText(adventure.title)
}
