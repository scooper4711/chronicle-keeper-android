package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// Reading the account from paizo.com and saving it. Not a file of the Swift's, whose CharacterStore.swift holds it:
// each published property is two flows here, so the store is split in three.

/**
 * Reads the account again, then starts looking up the covers of any adventures that are new, without waiting
 * for them: a first pass over a long history takes a while, and signing in shouldn't. The saved data stays as
 * it was when reading fails, and then paizo.com is asked for nothing more: it may have refused the password.
 */
suspend fun CharacterStore.refresh() {
    val isRead = readAccount()
    startCoverPass()
    nameUnreportedSheets()
    if (isRead) startRewardFetch()
}

/** False when nothing was read: it failed, the user signed out, or another refresh is reading. */
internal suspend fun CharacterStore.readAccount(): Boolean {
    if (mutableIsRefreshing.value) return false
    mutableIsRefreshing.value = true
    val signOutsBefore = signOuts
    try {
        if (!readAndSave()) return false
        downloadCard()
        // A new user may have hundreds: they download after the refresh, which ends here (R1.7).
        startBoonDownloads()
        return true
    } finally {
        // Signing out ended this refresh for everyone else, and another may have begun since: that one's to end.
        if (signOuts == signOutsBefore) mutableIsRefreshing.value = false
    }
}

/**
 * The Swift's `do` block of `readAccount`: fetches the account and saves it unless the user signed out while it
 * was read. False when the refresh ends here.
 */
internal suspend fun CharacterStore.readAndSave(): Boolean {
    refreshProgress.value?.reset()
    val signOutsBefore = signOuts
    try {
        val read = fetchAccount()
        if (signOuts != signOutsBefore) return false
        val fresh = read.copy(covers = snapshot?.covers.orEmpty())
        repository.saveSnapshot(fresh)
        snapshot = fresh
        mutableLastRefresh.value = fresh.fetchedAt
        mutableErrorMessage.value = null
        rebuild()
        // Only a roster just read from paizo.com says a session moved: another device's may be older (#55).
        followMovedSessions()
        locateChronicleFiles()
        findClaimableRewards()
    } catch (error: Exception) {
        // Only this refresh's own cancellation goes through: a timeout inside the fetch is a failure like another.
        currentCoroutineContext().ensureActive()
        if (signOuts == signOutsBefore) mutableErrorMessage.value = FailureMessage.text(error)
        return false
    }
    return true
}
