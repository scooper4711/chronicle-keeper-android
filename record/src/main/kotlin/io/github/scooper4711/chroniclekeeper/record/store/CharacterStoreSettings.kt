package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import kotlin.coroutines.cancellation.CancellationException

// The user's settings: read, changed and saved. Not a file of the Swift's, whose CharacterStore.swift holds them:
// each published property is two flows here, so the store is split in three.

/**
 * Reads the user's settings. When they can't be read, nothing is saved until they can: saving the little that
 * was read would overwrite the files.
 */
internal fun CharacterStore.loadSettings() {
    try {
        mutableAllSettings.value = repository.loadSettings()
        unreadableSettings = null
        mutableSettingsAreFromNewerVersion.value = false
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        unreadableSettings = FailureMessage.text(error)
        mutableSettingsAreFromNewerVersion.value = (error as? RepositoryError)?.isFromNewerVersion == true
        mutableErrorMessage.value = unsavedMessage
    }
}

/**
 * Changes several characters' settings as one and saves once, so a stop between the steps of a move can't save
 * half of it (#215 there): one character without what it gave, the other without what it took. Nothing is saved
 * when nothing changed.
 */
internal fun CharacterStore.updateAll(change: (Map<String, CharacterSettings>) -> Map<String, CharacterSettings>) {
    if (unreadableSettings != null) {
        mutableErrorMessage.value = unsavedMessage
        return
    }
    val changed = change(allSettings.value)
    if (changed == allSettings.value) return
    mutableAllSettings.value = changed
    saveSettings()
}

internal fun CharacterStore.saveSettings() {
    try {
        repository.saveSettings(allSettings.value)
        mutableErrorMessage.value = null
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        mutableErrorMessage.value = FailureMessage.text(error)
    }
    rebuild()
}
