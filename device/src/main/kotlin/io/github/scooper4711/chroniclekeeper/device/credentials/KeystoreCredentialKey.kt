package io.github.scooper4711.chroniclekeeper.device.credentials

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * An AES-256 key in the Android Keystore under `alias`, made on first use. It never leaves the Keystore, so a file
 * sealed with it opens only on this device, for this app. It needs no unlock by the user: a refresh signs in again
 * in the background, as the Apple app does from the Keychain.
 *
 * The only part of the store that needs Android; it holds no logic of its own and is not run by the unit tests.
 */
class KeystoreCredentialKey(private val alias: String) : CredentialKey {
    override fun key(): SecretKey {
        val existing = keyStore().getKey(alias, null)
        if (existing is SecretKey) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(specification())
        return generator.generateKey()
    }

    override fun forget() {
        val store = keyStore()
        if (store.containsAlias(alias)) store.deleteEntry(alias)
    }

    override fun toString(): String = "KeystoreCredentialKey"

    private fun specification(): KeyGenParameterSpec =
        KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_BITS)
            // Both are the defaults, written out so a reader doesn't have to know them.
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(false)
            .build()

    private fun keyStore(): KeyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }

    companion object {
        /** The Android Keystore's provider name. */
        const val PROVIDER = "AndroidKeyStore"

        /** The alias of the app's one key for the account. */
        const val ALIAS = "chronicle-keeper.paizo-account"

        private const val KEY_BITS = 256
    }
}
