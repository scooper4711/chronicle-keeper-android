package io.github.scooper4711.chroniclekeeper.device.credentials

import java.io.File

/** Makes the app's credential store: the account sealed in the no-backup folder with a key in the Keystore. */
object DeviceCredentials {
    /** The sealed file's name in the app's no-backup folder. */
    const val FILE_NAME = "paizo-account.sealed"

    /**
     * The store for the app. The app passes `context.noBackupFilesDir`, which is never backed up or moved to another
     * device, and keeps the default alias.
     */
    fun store(noBackupFolder: File, alias: String = KeystoreCredentialKey.ALIAS): SealedCredentialFile =
        SealedCredentialFile(File(noBackupFolder, FILE_NAME), KeystoreCredentialKey(alias))
}
