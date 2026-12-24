package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.tabletopkit.accounts.AccountPurpose
import io.github.scooper4711.tabletopkit.accounts.KeptPassword
import io.github.scooper4711.tabletopkit.accounts.RefusalFile
import io.github.scooper4711.tabletopkit.accounts.SealedCredentialFile
import io.github.scooper4711.tabletopkit.accounts.android.DeviceCredentials
import java.io.File

/**
 * Where the app keeps the paizo.com account: sealed in the no-backup folder with a key in the Keystore. The Swift's
 * `KeychainCredentialStore`. None of the three names may ever change: a new one of any would sign everyone out.
 */
object PaizoAccount {
    /** The sealed file's name in the app's no-backup folder. */
    const val FILE_NAME = "paizo-account.sealed"

    /** The alias of the app's one key for the account in the Android Keystore. */
    const val KEY_ALIAS = "chronicle-keeper.paizo-account"

    /** The empty file that is there while paizo.com has refused the kept password. */
    const val REFUSAL_NAME = "paizo-account.refused"

    /** What the file is sealed for. */
    const val PURPOSE = "io.github.scooper4711.chroniclekeeper: paizo.com account"

    /** The kept account for the app: the store, and beside it the mark of a refusal. Make one, and share it. */
    fun password(noBackupFolder: File): KeptPassword =
        KeptPassword(store(noBackupFolder), RefusalFile(File(noBackupFolder, REFUSAL_NAME)))

    /**
     * The store for the app. The app passes `context.noBackupFilesDir`, which is never backed up or moved to another
     * device, and keeps the default alias.
     */
    fun store(noBackupFolder: File, alias: String = KEY_ALIAS): SealedCredentialFile =
        DeviceCredentials.store(
            File(noBackupFolder, FILE_NAME), alias, AccountPurpose(PURPOSE, password = "the paizo.com password")
        )
}
