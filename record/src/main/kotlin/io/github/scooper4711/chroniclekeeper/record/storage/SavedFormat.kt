package io.github.scooper4711.chroniclekeeper.record.storage

import kotlinx.serialization.json.Json

/**
 * The one `Json` every saved file is read and written with, so the files have one format.
 *
 * Unknown keys are refused on purpose: a file this build can't fully read (a newer build wrote it, or it is damaged)
 * must fail loudly. Read leniently, it would be saved again without what this build didn't understand, and that
 * data would be lost for good.
 *
 * A property that may be null has no default, or the default null: with nulls left out, a missing key takes the
 * default, so a null saved for a property with another default would come back as that default.
 */
object SavedFormat {
    val json: Json = Json {
        explicitNulls = false
        encodeDefaults = true
        ignoreUnknownKeys = false
        prettyPrint = true
    }
}
