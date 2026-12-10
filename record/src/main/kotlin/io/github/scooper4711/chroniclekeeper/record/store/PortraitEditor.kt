package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore

/**
 * Changes one character's portrait, wherever the new picture comes from, and reports failures through the store.
 * Called on the store's thread, as the store is.
 *
 * The app module decodes and scales the picture and hands `save` the PNG's bytes, so the Swift's failure to decode
 * one can't happen here. Not ported yet: `paste(from:)`, which waits for the app module's clipboard, and
 * `usePortrait(fromSheet:source:)`, which reads Demiplane (requirement A1.3).
 */
class PortraitEditor(
    private val number: String,
    private val store: CharacterStore,
    private val portraits: PortraitStore
) {
    /** Saves the picture as the portrait and removes the one it replaces. */
    fun save(png: ByteArray) {
        val previous = currentFileName
        val name = store.attempt { portraits.save(png, number) } ?: return
        store.update(number) { it.copy(portraitFileName = name) }
        // A name that isn't a plain file name has no file (`PortraitStore.file`): removing it does nothing.
        if (previous != name) store.attempt { portraits.remove(previous) }
    }

    fun remove() {
        val previous = currentFileName
        store.update(number) { it.copy(portraitFileName = "") }
        store.attempt { portraits.remove(previous) }
    }

    /** The Swift reads `allSettings`, which went with syncing; a character without settings has no portrait. */
    private val currentFileName: String
        get() = store.settings(number).portraitFileName
}
