package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.recordfiles.Cell
import io.github.scooper4711.chroniclekeeper.recordfiles.PurchasesFile

/**
 * Finds the character a line names. What the file says never becomes a character's number itself: the number is
 * always one the app has.
 */
internal class CharacterFinder(characters: List<CharacterRecord>) {
    private val byNumber = characters.associateBy { it.id }
    private val byShortNumber = characters.groupBy { it.id.substringAfterLast('-') }
    private val byName = characters.groupBy { PlainText.of(it.name) }
    private val players = characters.map { it.id.substringBefore('-') }.toSet()

    /** The full number, "2001" or a name that only one character has. `chosen` are the player's answers by text. */
    fun character(cell: Cell<String>, chosen: Map<String, String>): CharacterRecord {
        val text = cell.value ?: throw LineStop(WaitReason.Missing(PurchasesFile.Heading.Character.heading))
        val number = text.map { if (it in DASHES) '-' else it }.joinToString("")
        return byNumber[number] ?: unlessAnotherPlayers(number, chosen[text]) ?: onlyOne(text, number)
    }

    /** The player's answer, which can't make another player's character one of theirs. */
    private fun unlessAnotherPlayers(number: String, chosen: String?): CharacterRecord? {
        val player = fullNumber.matchEntire(number)?.groupValues?.get(1)
        if (player != null && player !in players) throw LineStop(LineRefusal.AnotherPlayer(number))
        return chosen?.let(byNumber::get)
    }

    private fun onlyOne(text: String, number: String): CharacterRecord {
        val fits = byShortNumber[number] ?: byName[PlainText.of(text)].orEmpty()
        if (fits.size > 1) throw LineStop(WaitReason.SeveralCharacters(text))
        return fits.firstOrNull() ?: throw LineStop(WaitReason.UnknownCharacter(text))
    }

    private companion object {
        /** En dash, em dash and minus sign, which programs write for a hyphen. */
        const val DASHES = "\u2013\u2014\u2212"
        val fullNumber = Regex("([0-9]+)-[0-9]+")
    }
}
