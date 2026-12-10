package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.record.storage.characterSheet

// A character's sheet: a link or a file, whichever was given last (R3.3, #82). Only what the rest of the store calls
// is here so far; attaching and removing a sheet come with the store's part two.

/** Each character's sheet file in the library, by character number. */
internal fun CharacterStore.locatedCharacterSheets(): Map<String, CharacterSheetFile> {
    val library = chronicleLibrary.value ?: return emptyMap()
    val files = LinkedHashMap<String, CharacterSheetFile>()
    for (record in roster.value.characters) {
        // Assigning nil in the Swift removes the key.
        val sheet = library.characterSheet(record.id)
        if (sheet != null) files[record.id] = sheet else files.remove(record.id)
    }
    return files
}
