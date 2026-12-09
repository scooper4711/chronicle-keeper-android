package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * The covers of the adventures a session names without a scenario number: standalone adventures, Adventure Path
 * volumes, modules, one-shots, and the intros that only a catalog numbers. The app ships with them, as paizo.com
 * and a catalog spell these names too differently to search for one by the other, and Paizo sanctions few more.
 *
 * The Swift reads the table from a file in its bundle. `record/` has no bundle, so this is made from the file's
 * text (`CoverTable.from`), which the app hands over; nothing here looks for the file.
 */
class CoverTable internal constructor(rows: List<Row>) {
    /** One adventure as the table's file lists it, under the name and campaign code Warhorn gives it. */
    internal class Row(val campaign: String, val name: String, val cover: String)

    private val entries: List<TableEntry> = rows.mapNotNull(TableEntry::from)

    val isEmpty: Boolean
        get() = entries.isEmpty()

    /** The cover of the adventure whose name is most like the session's, or null when none is like it. */
    fun cover(adventure: AdventureEntry): String? {
        val key = AdventureTitle.nameKey(adventure.title)
        var best: TableEntry? = null
        var bestLikeness = 0
        for (entry in entries.filter { it.campaign == adventure.campaign }) {
            val likeness = entry.likeness(key)
            if (likeness > bestLikeness) {
                best = entry
                bestLikeness = likeness
            }
        }
        return best?.cover
    }

    companion object {
        val empty = CoverTable(emptyList())

        private val json = Json { ignoreUnknownKeys = true }

        /**
         * The table the file's text holds, `[{"campaign": "PFS2", "name": "…", "cover": "https://…"}]`. Like the
         * Swift's `try?`, text that isn't that gives an empty table, since the covers are decoration. The Swift
         * also refuses a row whose cover isn't an address; here such a row is left out by `CoverHost`.
         */
        fun from(text: String): CoverTable = try {
            CoverTable(json.decodeFromString(ListSerializer(RowWire.serializer()), text).map { it.row })
        } catch (_: SerializationException) {
            empty
        } catch (_: IllegalArgumentException) {
            empty
        }
    }

    /** The table's file as it is read: a wire class of its own, since the file is not a saved type. */
    @Serializable
    private class RowWire(val campaign: String, val name: String, val cover: String) {
        val row: Row
            get() = Row(campaign, name, cover)
    }
}

/** An adventure of the table, with its name taken apart once so that looking a cover up compares only keys. */
private class TableEntry private constructor(
    val campaign: Campaign,
    val cover: String,
    /** The whole name's key: "troubleundersampletownpart1upperlevelfrompf2samplestarterbox". */
    private val nameKey: String,
    /**
     * The keys of the stretches between the name's punctuation that are long enough to tell adventures apart:
     * "troubleundersampletown" and "frompf2samplestarterbox".
     */
    private val partKeys: List<String>
) {
    /**
     * How much of this adventure's name a session's name has, in letters; nothing when they aren't alike. The
     * same name is the most alike. Otherwise the parts the session's name has count, since paizo.com names a
     * box's halves differently from the catalog, and the volumes of an Adventure Path share its name but not their
     * own.
     */
    fun likeness(key: String): Int {
        if (AdventureTitle.isSameKey(nameKey, key)) return Int.MAX_VALUE
        return partKeys.filter { key.contains(it) }.sumOf { it.codePointCount(0, it.length) }
    }

    companion object {
        private val partBreakPattern = Regex("[:\u2014\u2013()\\[\\],#]| - ")

        fun from(row: CoverTable.Row): TableEntry? {
            val campaign = WarhornScenario.campaigns[row.campaign]
            if (campaign == null || !CoverHost.isAllowed(row.cover)) return null
            val title = WarhornScenario.title(row.name)
            val parts = title.split(partBreakPattern).map { AdventureTitle.nameKey(it) }
                .filter { it.codePointCount(0, it.length) >= AdventureTitle.SHORTEST_NAME_INSIDE_ANOTHER }
            return TableEntry(campaign, row.cover, AdventureTitle.nameKey(title), parts)
        }
    }
}
