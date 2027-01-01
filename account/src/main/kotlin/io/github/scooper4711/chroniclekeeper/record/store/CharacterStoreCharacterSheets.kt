package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.record.storage.characterSheet
import io.github.scooper4711.chroniclekeeper.record.storage.removeCharacterSheet
import io.github.scooper4711.chroniclekeeper.record.storage.saveCharacterSheet

// A character's sheet: a link or a file, whichever was given last (R3.3, #82).

/**
 * Keeps a file as the character's sheet, in place of its link or file. `data` is the file's bytes and `name` its
 * name, which the app module reads from the document the user picked. False when it couldn't be kept, which shows as
 * an error.
 */
fun CharacterStore.attachCharacterSheet(data: ByteArray, name: String, characterNumber: String): Boolean {
    val library = chronicleLibrary.value ?: return false
    val saved = attempt { library.saveCharacterSheet(data, name, characterNumber) } ?: return false
    mutableCharacterSheetFiles.value = characterSheetFiles.value + (characterNumber to saved)
    update(characterNumber) { it.copy(characterSheetLink = "") }
    return true
}

/** Removes the character's sheet file. False when it couldn't be removed. */
fun CharacterStore.removeCharacterSheet(characterNumber: String): Boolean {
    val library = chronicleLibrary.value ?: return false
    if (attempt { library.removeCharacterSheet(characterNumber) } == null) return false
    mutableCharacterSheetFiles.value = characterSheetFiles.value - characterNumber
    return true
}

/** Makes a link the character's sheet, in place of its file. */
fun CharacterStore.useCharacterSheetLink(link: String, characterNumber: String) {
    if (characterSheetFiles.value[characterNumber] != null && !removeCharacterSheet(characterNumber)) return
    update(characterNumber) { it.copy(characterSheetLink = link) }
}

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
