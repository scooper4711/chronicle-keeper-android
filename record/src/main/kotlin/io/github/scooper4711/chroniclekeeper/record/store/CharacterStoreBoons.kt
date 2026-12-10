package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.storage.BoonLibrary
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** How far the boon downloads have come, for the status bar. */
data class BoonDownloadCount(val done: Int, val total: Int)

// Boon PDFs: finding the ones in the library and downloading the rest.

/** Starts keeping boon PDFs, finds the ones already in the library, and downloads the rest. */
suspend fun CharacterStore.useBoonDownloads(downloads: BoonDownloads) {
    mutableBoonDownloads.value = downloads
    locateBoonFiles()
    if (lastRefresh.value != null) downloadMissingBoons()
}

/** Downloads each boon whose PDF isn't in the library yet, and waits for them. */
suspend fun CharacterStore.downloadMissingBoons() {
    startBoonDownloads()
    waitForBoons()
}

/**
 * Starts downloading the missing boons, one after another, without holding up whoever asked: a new user may have
 * hundreds (R1.7). One run at a time: asked during one, it has the run look again when it ends, since a refresh
 * may have brought boons the run didn't know of.
 */
internal fun CharacterStore.startBoonDownloads() {
    val downloads = boonDownloads.value ?: return
    if (boonFetch != null) {
        boonsToRecheck = true
        return
    }
    val missing = missingBoons(snapshot?.boons.orEmpty(), downloads.library)
    if (missing.isEmpty()) return
    val signOutsBefore = signOuts
    mutableBoonDownload.value = BoonDownloadCount(done = 0, total = missing.size)
    boonFetch = scope.launch {
        val finished = download(missing, downloads, signOutsBefore)
        if (signOuts != signOutsBefore) return@launch
        boonFetch = null
        mutableBoonDownload.value = null
        // Only after a run that got through: one that failed leaves the rest to the next refresh.
        if (boonsToRecheck && finished) {
            boonsToRecheck = false
            startBoonDownloads()
        }
    }
}

/** Waits for the boon downloads under way, if there are any. */
suspend fun CharacterStore.waitForBoons() {
    boonFetch?.join()
}

/** Stops the boon downloads, as when signing out. */
internal fun CharacterStore.stopBoonDownloads() {
    boonFetch?.cancel()
    boonFetch = null
    mutableBoonDownload.value = null
    boonsToRecheck = false
}

/**
 * Downloads the boons in turn, and says whether it got through them all. The first failure stops them and says
 * why; signing out stops them quietly and keeps nothing more. A cancellation goes through, as a canceled run
 * shows nothing.
 */
private suspend fun CharacterStore.download(
    missing: List<Pair<Boon, File>>,
    downloads: BoonDownloads,
    signOutsBefore: Int
): Boolean {
    for ((boon, file) in missing) {
        if (!currentCoroutineContext().isActive || signOuts != signOutsBefore) return false
        try {
            val data = downloads.source.pdf(boon)
            if (data == null) {
                if (signOuts == signOutsBefore) mutableUnavailableBoons.value = unavailableBoons.value + boon.id
                countBoonDone()
                continue
            }
            if (signOuts != signOutsBefore) return false
            downloads.library.save(data, file)
            mutableBoonFiles.value = boonFiles.value + (boon.id to file)
            mutableUnavailableBoons.value = unavailableBoons.value - boon.id
            countBoonDone()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (signOuts == signOutsBefore && currentCoroutineContext().isActive) {
                mutableErrorMessage.value = FailureMessage.text(error)
            }
            return false
        }
    }
    return true
}

/** The Swift's `boonDownload?.done += 1`. */
private fun CharacterStore.countBoonDone() {
    mutableBoonDownload.value = boonDownload.value?.let { it.copy(done = it.done + 1) }
}

private fun CharacterStore.missingBoons(boons: List<Boon>, library: BoonLibrary): List<Pair<Boon, File>> {
    locateBoonFiles()
    val files = library.fileURLs(boons)
    return boons.mapNotNull { boon ->
        val file = files[boon.id]
        if (boonFiles.value[boon.id] != null || file == null) null else Pair(boon, file)
    }
}

internal fun CharacterStore.locateBoonFiles() {
    val library = boonDownloads.value?.library ?: return
    mutableBoonFiles.value = library.fileURLs(snapshot?.boons.orEmpty()).filter { library.hasFile(it.value) }
}
