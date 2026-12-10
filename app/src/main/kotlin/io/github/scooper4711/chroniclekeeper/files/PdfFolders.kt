package io.github.scooper4711.chroniclekeeper.files

import io.github.scooper4711.chroniclekeeper.SessionPlaces
import io.github.scooper4711.chroniclekeeper.record.storage.BoonLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import java.io.File

/**
 * The only folders the app hands PDFs on from (`FileProvider`, `res/xml/file_paths.xml` names the same four): the
 * account's boons and chronicle sheets under the app's files folder, and the demo's under its cache folder. Not the
 * whole files or cache folder: the account's saved JSON and the portraits are there, and the credentials are in the
 * no-backup folder.
 */
object PdfFolders {
    /** Which of the app's folders a path is relative to. */
    enum class Root { FILES, CACHE }

    /** A folder below `root`, without a trailing slash. */
    data class Place(val root: Root, val path: String)

    /** The demo's folders in the cache folder, as `AccountSession.startDemo` names them. */
    const val DEMO_BOONS = "Demo Boons"
    const val DEMO_CHRONICLES = "Demo Chronicles"

    private val account = File(SessionPlaces.ACCOUNT_FOLDER)

    val places: List<Place> = listOf(
        Place(Root.FILES, BoonLibrary.under(account).folder.path),
        Place(Root.FILES, ChronicleLibrary.under(account).folder.path),
        Place(Root.CACHE, DEMO_BOONS),
        Place(Root.CACHE, DEMO_CHRONICLES)
    )

    /** The provider's authority for the app `applicationId`. */
    fun authority(applicationId: String): String = "$applicationId.files"
}
