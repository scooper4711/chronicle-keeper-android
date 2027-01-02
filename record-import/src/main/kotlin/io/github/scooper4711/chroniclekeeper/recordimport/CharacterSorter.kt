package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord

/** Lines given to their characters. */
internal class SortedLines<Row>(
    /** In the order of their first line. */
    val byCharacter: List<Pair<CharacterRecord, List<AskedLine<Row>>>>,
    val stopped: List<LineReport>
)

/** Gives each line to its character. */
internal class CharacterSorter(characters: List<CharacterRecord>) {
    private val finder = CharacterFinder(characters)

    /** Lines left out, without a character, or of a character with too many of them go no further. */
    fun <Row> sort(lines: List<AskedLine<Row>>): SortedLines<Row> {
        val stopped = mutableListOf<LineReport>()
        val characters = linkedMapOf<String, CharacterRecord>()
        val byNumber = linkedMapOf<String, MutableList<AskedLine<Row>>>()
        for (line in lines) {
            try {
                if (line.answer.isLeftOut) throw LineStop(LineOutcome.LeftOut)
                val character = finder.character(line.names.character, line.characters)
                characters[character.id] = character
                byNumber.getOrPut(character.id) { mutableListOf() }.add(line)
            } catch (stop: LineStop) {
                stopped.add(line.report(stop.outcome))
            }
        }
        val (tooMany, taken) = byNumber.entries.partition { it.value.size > ImportLimits.PER_CHARACTER }
        for ((number, refused) in tooMany) stopped += refused.map { it.report(TOO_MANY).copy(character = number) }
        return SortedLines(taken.map { (number, own) -> characters.getValue(number) to own }, stopped)
    }

    companion object {
        val TOO_MANY = LineOutcome.Refused(LineRefusal.TooManyForCharacter(ImportLimits.PER_CHARACTER))
    }
}
