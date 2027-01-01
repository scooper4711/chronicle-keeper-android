package io.github.scooper4711.chroniclekeeper

import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayEndpoints
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import java.io.File
import java.net.URI

/** Where the session keeps the user's files, and where it may send a request body: what needs no `Context`. */
object SessionPlaces {
    /** The account's folder under the app's files folder: the snapshot, the settings, boons, sheets, portraits. */
    const val ACCOUNT_FOLDER = "Account"

    /**
     * The hosts a request with a body may go to: the sign-in form is the only one the session posts, to paizo.com.
     * The Warhorn catalog posts too, but the session doesn't search it yet.
     */
    val bodyHosts: Set<String> = setOf(URI(OrganizedPlayEndpoints().base).host)

    /** The account's folder under `filesFolder` (`Context.filesDir`). */
    fun accountFolder(filesFolder: File): File = File(filesFolder, ACCOUNT_FOLDER)

    /** The portraits, in the account's folder as the store's other files are. */
    fun portraits(filesFolder: File): PortraitStore = PortraitStore.under(accountFolder(filesFolder))

    /** The demo's portraits, in the cache folder as its boons and sheets are, apart from the user's (#52). */
    fun demoPortraits(cacheFolder: File): PortraitStore = PortraitStore(File(cacheFolder, "DemoPortraits"))
}
