package io.github.scooper4711.chroniclekeeper

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.github.scooper4711.chroniclekeeper.device.card.CardTrimmer
import io.github.scooper4711.chroniclekeeper.device.credentials.DeviceCredentials
import io.github.scooper4711.chroniclekeeper.device.network.OkHttpHttpClient
import io.github.scooper4711.chroniclekeeper.device.pdf.DemoPdf
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayClient
import io.github.scooper4711.chroniclekeeper.record.networking.PacedHttpClient
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.networking.RetryPolicy
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import kotlinx.coroutines.CoroutineScope

/**
 * Makes the account session on this device: the Swift's `LiveAccount.standard()`, with the real paizo.com, the
 * credential store in the no-backup folder and the app's own files. `make` reads files and the Keystore, so it runs
 * in the store's lane (`AppScreen` calls it there), and only once, so the app has one credential store for its life.
 */
class SessionFactory(private val context: Context, private val lane: CoroutineScope) {
    fun make(): AccountSession {
        val credentials = DeviceCredentials.store(context.noBackupFilesDir)
        val progress = RefreshProgress()
        val http = OkHttpHttpClient(BuildConfig.VERSION_NAME, SessionPlaces.bodyHosts, ::isOnline)
        // paizo.com gets a pause between one answer and the next request (R9.7), and a step that stumbles is tried
        // again, at most 5 times, after 1 to 5 seconds (R9.8).
        val client = OrganizedPlayClient(
            PacedHttpClient(http), credentials, tally = progress, retry = RetryPolicy.PAIZO
        )
        val folder = SessionPlaces.accountFolder(context.filesDir).apply { mkdirs() }
        val live = AccountSession.LiveAccount(
            client = client,
            credentials = credentials,
            repository = FileCharacterRepository(folder),
            progress = progress,
            temporaryFolder = context.cacheDir,
            drawBoon = DemoPdf::boon,
            drawPage = DemoPdf::page,
            trimCard = CardTrimmer(context.cacheDir)::trim
        )
        return AccountSession(live, lane)
    }

    /** Whether the system has a network that reaches the internet; Android says "no such host" when it hasn't. */
    private fun isOnline(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
}
