package io.github.scooper4711.chroniclekeeper.files

import io.github.scooper4711.chroniclekeeper.SessionPlaces
import io.github.scooper4711.chroniclekeeper.device.card.TemporaryCards
import io.github.scooper4711.chroniclekeeper.record.demo.DemoBoons
import io.github.scooper4711.chroniclekeeper.record.demo.DemoChronicles
import io.github.scooper4711.chroniclekeeper.record.storage.BoonLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import java.io.File

/**
 * The only folders the app hands files on from (`FileProvider`, `res/xml/file_paths.xml` names the same five): the
 * account's boons and chronicle sheets under the app's files folder, the demo's under its cache folder, and the cache
 * folder where the camera app writes the photo of a paper sheet (`SheetPictures`). Not the
 * whole files or cache folder: the account's saved JSON and the portraits are there, and the credentials are in the
 * no-backup folder.
 */
object PdfFolders {
    /** Which of the app's folders a path is relative to. */
    enum class Root { FILES, CACHE }

    /** A folder below `root`, without a trailing slash. */
    data class Place(val root: Root, val path: String)

    private val account = File(SessionPlaces.ACCOUNT_FOLDER)

    val places: List<Place> = listOf(
        Place(Root.FILES, BoonLibrary.under(account).folder.path),
        Place(Root.FILES, ChronicleLibrary.under(account).folder.path),
        Place(Root.CACHE, DemoBoons.FOLDER),
        Place(Root.CACHE, DemoChronicles.FOLDER),
        Place(Root.CACHE, TemporaryCards.PICTURE_FOLDER)
    )

    /** The provider's authority for the app `applicationId`. */
    fun authority(applicationId: String): String = "$applicationId.files"
}
