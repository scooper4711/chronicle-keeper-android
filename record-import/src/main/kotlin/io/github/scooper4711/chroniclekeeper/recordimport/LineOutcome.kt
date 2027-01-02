package io.github.scooper4711.chroniclekeeper.recordimport

/** What becomes of a line. */
sealed interface LineOutcome {
    data object Adds : LineOutcome

    /** Values that were empty in the app, by heading. */
    data class Fills(val headings: List<String>) : LineOutcome

    /** Nothing in it is new. */
    data object IsThere : LineOutcome

    /** The player left it out. */
    data object LeftOut : LineOutcome
    data class Waits(val reason: WaitReason) : LineOutcome

    /** No answer lets it in. */
    data class Refused(val reason: LineRefusal) : LineOutcome
}

/** What a line waits for: an answer, or a change in the file. */
sealed interface WaitReason {
    data class Unreadable(val heading: String, val text: String) : WaitReason
    data class SettledByFile(val heading: String, val text: String) : WaitReason
    data class Missing(val heading: String) : WaitReason
    data class UnknownCharacter(val text: String) : WaitReason
    data class SeveralCharacters(val text: String) : WaitReason

    /** A line without an adventure's number that is none of the character's sessions. */
    data class NeedsAdventure(val text: String) : WaitReason

    /** The character played it more than once, and the date doesn't say which one is meant. */
    data class SeveralSessions(val keys: List<String>) : WaitReason

    /** More than one line is for this adventure. */
    data class SeveralLines(val title: String) : WaitReason

    /** This column and its ID name different sessions. */
    data class DiffersFromID(val heading: String) : WaitReason
    data class SameNumberTwice(val number: Int) : WaitReason

    /** More than one line has the ID of this purchase, as when a row was copied to add another one. */
    data class SamePurchaseTwice(val name: String) : WaitReason

    /** Another session of the character has this number. */
    data class NumberTaken(val number: Int, val key: String) : WaitReason
    data object NeedsPrice : WaitReason

    /** The list's price is for this many, and the line doesn't say whether it means so many. */
    data class PriceIsForSeveral(val count: Int) : WaitReason
    data class NotPlayed(val adventure: String) : WaitReason
    data class NoSuchChronicle(val number: Int, val last: Int) : WaitReason
    data class SeveralChronicles(val number: Int) : WaitReason
    data object SoldBeforeBought : WaitReason

    /** A repeat without a Replay, where nothing can be bought or sold. */
    data class DoesNotCount(val title: String) : WaitReason

    /** Only an ID says where it belongs, and the app doesn't know it. */
    data class PlaceUnknown(val heading: String) : WaitReason

    /** It uses a counted Chronicle number that the player hasn't confirmed. */
    data object CountedNumber : WaitReason

    /** The character has this item for this price, bought after another adventure. */
    data class AtAnotherPlace(val place: Landing) : WaitReason
}

sealed interface LineRefusal {
    data class AnotherPlayer(val number: String) : LineRefusal

    /** Season 0: how a character was made, which is no adventure. */
    data object NoAdventure : LineRefusal

    /** The app keeps no ledger for the character's campaign. */
    data object NoLedger : LineRefusal
    data class TooManyForCharacter(val limit: Int) : LineRefusal
}

/** What the player should know of a line that goes in. */
sealed interface LineNote {
    /** The app doesn't know this ID for the character, so it counts as none. */
    data class UnknownID(val heading: String) : LineNote
    data object ListPrice : LineNote
    data object NotInList : LineNote
    data object NoLevelOrRarity : LineNote

    /** The app has another value, which stays. */
    data class Keeps(val heading: String) : LineNote

    /** This value isn't taken. */
    data class NotTaken(val heading: String, val text: String) : LineNote

    /** It came in with an earlier import of this file, and the player changed it since. */
    data object ChangedSince : LineNote
}
