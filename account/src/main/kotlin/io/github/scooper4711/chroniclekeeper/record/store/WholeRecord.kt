package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import java.io.File

/**
 * What only `import-writer` may use: it writes the whole record at once, with copies and a note for undoing it. A
 * screen changes one character through `CharacterStore.update`. Swift's `package` says the same there.
 */
@RequiresOptIn("Only import-writer writes the whole record. Use CharacterStore.update.", RequiresOptIn.Level.ERROR)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
annotation class WholeRecord

/**
 * Saves every character's settings in one go. Null when it worked, and otherwise why it didn't. A save that works
 * clears the store's message, so an older one, as of a refresh, never passes for a failed save.
 */
@WholeRecord
fun CharacterStore.saveWholeRecord(settings: Map<String, CharacterSettings>): String? {
    // `updateAll` says nothing of a save that had nothing to do, and would leave an older message.
    if (settings == allSettings.value) return null
    updateAll { settings }
    return errorMessage.value
}

/** The record as the files have it, which differs from what the app shows after a save that failed. */
@WholeRecord
fun CharacterStore.savedRecord(): Map<String, CharacterSettings> = repository.loadSettings()

/** The files the record is in, in the order they are written; none when it is only in memory. */
@WholeRecord
val CharacterStore.recordFiles: List<File>
    get() = repository.recordFiles

/** The characters and sessions as last read from paizo.com, in its order. */
@WholeRecord
val CharacterStore.accountAsRead: AccountSnapshot?
    get() = snapshot
