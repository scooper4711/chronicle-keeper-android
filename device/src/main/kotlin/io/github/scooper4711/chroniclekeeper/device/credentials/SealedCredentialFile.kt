package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.chroniclekeeper.record.networking.CredentialStore
import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import io.github.scooper4711.chroniclekeeper.record.storage.AtomicFile
import java.io.File
import java.nio.charset.CharacterCodingException
import java.nio.file.Files

/**
 * Keeps the paizo.com account in one small file, sealed with a key from `source` (see `SealedAccount` for the
 * layout). The Swift's `KeychainCredentialStore`: Android has no item for a password, so the app passes a file in
 * its no-backup folder and a key in the Android Keystore, and the account stays on the device.
 *
 * Only sealed bytes are ever written, temporary files included. The three calls take one lock, since the store's
 * lane and a sign-in may call at once.
 */
class SealedCredentialFile(private val file: File, private val source: CredentialKey) : CredentialStore {
    private val lock = Any()

    /**
     * The account, or null when there is none or it can't be read: no file, a damaged or foreign file, a key that
     * is gone or refused, a failure reading the file. Never throws, writes nothing, and leaves a file it can't read
     * where it is: the next `save` replaces it.
     */
    override fun load(): Credentials? = synchronized(lock) {
        try {
            read()
        } catch (ignored: Exception) {
            // Whatever failed, the user signs in again; what failed, and its message, go nowhere.
            null
        }
    }

    /**
     * Seals `credentials` and replaces the file in one step. Throws `CredentialStoreError` when either fails.
     *
     * A key that refuses to seal is forgotten and a new one tried, once: a Keystore can keep a key it can no longer
     * use (after a system update, say), and without this nobody could sign in again, since only signing out removes
     * the key and there is nothing to sign out of. The file the old key sealed is the one this save replaces.
     */
    override fun save(credentials: Credentials) = synchronized(lock) {
        val sealed = try {
            sealedWithAKeyThatWorks(credentials)
        } catch (error: Exception) {
            throw CredentialStoreError.of(CredentialStoreError.SAVING, error)
        }
        try {
            AtomicFile.write(file, sealed)
        } catch (error: Exception) {
            throw CredentialStoreError.of(CredentialStoreError.SAVING, error)
        }
    }

    /**
     * Removes the file, then forgets the key. No file is not an error; a file that stays throws
     * `CredentialStoreError`. A key that can't be forgotten once the file is gone is not an error: without the
     * file it seals nothing.
     */
    override fun delete() = synchronized(lock) {
        try {
            Files.deleteIfExists(file.toPath())
        } catch (error: Exception) {
            throw CredentialStoreError.of(CredentialStoreError.REMOVING, error)
        }
        try {
            source.forget()
        } catch (ignored: Exception) {
            // The file is what held the account, and it is gone.
        }
    }

    private fun sealedWithAKeyThatWorks(credentials: Credentials): ByteArray =
        try {
            SealedAccount.seal(credentials, source)
        } catch (refused: CharacterCodingException) {
            // The password isn't text: no key is at fault, and the one there still opens the file.
            throw refused
        } catch (refused: Exception) {
            try {
                source.forget()
            } catch (ignored: Exception) {
                // The second try says what is wrong, if anything still is.
            }
            SealedAccount.seal(credentials, source)
        }

    /** Names neither the account nor the file's path. */
    override fun toString(): String = "SealedCredentialFile"

    private fun read(): Credentials? {
        if (!file.isFile || file.length() > SealedAccount.LARGEST_FILE) return null
        val bytes = Files.readAllBytes(file.toPath())
        // The file may have grown between the two looks.
        if (bytes.size > SealedAccount.LARGEST_FILE) return null
        return SealedAccount.open(bytes, source)
    }
}
