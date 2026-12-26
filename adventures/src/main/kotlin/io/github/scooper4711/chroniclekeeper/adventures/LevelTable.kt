package io.github.scooper4711.chroniclekeeper.adventures

/**
 * The levels of every published adventure, for the sessions paizo.com gives none for (#152). Wrong levels would
 * change a character's level, so an adventure this can't tell for certain has none here.
 */
class LevelTable(rows: List<AdventureRow>) {
    /** An adventure by its number ("1-15", "Quest 14") or its name's key, within the campaign. */
    private data class Key(val campaign: String, val name: String)

    private class Leveled(val campaign: String, val title: String, val levels: LevelRange)

    private val byCode: Map<Key, LevelRange>
    private val byName: Map<Key, LevelRange>

    init {
        val adventures = rows.mapNotNull(::leveled)
        byCode = unambiguous(adventures, AdventureCode::inText)
        byName = unambiguous(adventures, AdventureTitle::nameKey)
    }

    /**
     * By number within the campaign, as "1-15" is an adventure in three of them; without a number, by the whole
     * name. The campaign is given by its short name, which is the code Warhorn gives it ("PFS2").
     */
    fun levels(title: String, campaign: String): LevelRange? {
        val code = AdventureCode.inText(title) ?: return byName[Key(campaign, AdventureTitle.nameKey(title))]
        return byCode[Key(campaign, code)]
    }

    /** A row that has levels, with its title spelled as paizo.com does; null for any other. */
    private fun leveled(row: AdventureRow): Leveled? {
        val lowest = row.lowest ?: return null
        val highest = row.highest ?: return null
        if (row.campaign !in WarhornName.campaigns || lowest > highest) return null
        return Leveled(row.campaign, WarhornName.paizoTitle(row.name), LevelRange(lowest, highest))
    }

    /** The levels by what `name` makes of each title, without a name that two adventures of different levels share. */
    private fun unambiguous(adventures: List<Leveled>, name: (String) -> String?): Map<Key, LevelRange> {
        val levels = mutableMapOf<Key, MutableSet<LevelRange>>()
        for (adventure in adventures) {
            val key = name(adventure.title)?.takeIf { it.isNotEmpty() } ?: continue
            levels.getOrPut(Key(adventure.campaign, key)) { mutableSetOf() }.add(adventure.levels)
        }
        return levels.filterValues { it.size == 1 }.mapValues { it.value.single() }
    }

    companion object {
        /** The table the app ships with. */
        val bundled: LevelTable by lazy { LevelTable(AdventureRow.bundled) }

        /** A table that knows nothing, for what paizo.com's descriptions say alone. */
        val empty = LevelTable(emptyList())
    }
}
