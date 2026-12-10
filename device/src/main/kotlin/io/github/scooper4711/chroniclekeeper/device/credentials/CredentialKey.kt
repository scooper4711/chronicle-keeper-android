package io.github.scooper4711.chroniclekeeper.device.credentials

import javax.crypto.SecretKey

/**
 * Where the key that seals the account comes from. On a device it is a key in the Android Keystore
 * (`KeystoreCredentialKey`); the tests give a software key.
 *
 * Not a `fun interface`: forgetting the key is as much a part of it as getting one, and a default that forgets
 * nothing would let a key outlive the account by mistake.
 */
interface CredentialKey {
    /** The key, made on first use. It may throw anything the key's source throws. */
    fun key(): SecretKey

    /** Removes the key, so a sealed file left anywhere can no longer be opened. No key is not an error. */
    fun forget()
}
