package io.github.scooper4711.chroniclekeeper.adventures

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * One published adventure as the app's file lists it, under the name and campaign code Warhorn gives it. The file is
 * the Apple app's; `scripts/update-adventures.sh` copies it from the commit in `adventures.pin`.
 */
@Serializable
class AdventureRow(
    val campaign: String,
    val name: String,
    /** The levels it is for; Warhorn gives a few adventures none. */
    val lowest: Int? = null,
    val highest: Int? = null,
    /** The address of its cover, for an adventure a session names without a number. */
    val cover: String? = null
) {
    companion object {
        private const val FILE = "/adventures.json"
        private val json = Json { ignoreUnknownKeys = true }

        /**
         * The rows the app ships with, read once, when first asked for. Where the Swift goes on with no rows if the
         * file can't be read, this fails: a build without its table would hold no Chronicle and say nothing of it.
         */
        val bundled: List<AdventureRow> by lazy {
            val file = checkNotNull(AdventureRow::class.java.getResourceAsStream(FILE)) {
                "Reading the published adventures: $FILE is not in the app"
            }
            read(file.use { it.readBytes().decodeToString() })
        }

        /** The rows of the file's text, `[{"campaign": "PFS2", "name": "…", "lowest": 1, "highest": 4}]`. */
        fun read(text: String): List<AdventureRow> = json.decodeFromString(ListSerializer(serializer()), text)
    }
}
