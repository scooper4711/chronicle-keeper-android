package io.github.scooper4711.chroniclekeeper.record.networking

import java.util.concurrent.atomic.AtomicReference

/**
 * The Paizo account's email address and password. `toString` shows neither, so they can't reach a log, an exception's
 * message or a test's failure message.
 */
data class Credentials(val email: String, val password: String) {
    val isComplete: Boolean
        get() = email.isNotEmpty() && password.isNotEmpty()

    override fun toString(): String = "Credentials(hidden)"
}

/**
 * Where the Paizo account is kept between launches. The Swift file's `KeychainCredentialStore` and `KeychainError`
 * are not ported: Android's store, on a key in the Android Keystore, is in the `device` module (package D2).
 */
interface CredentialStore {
    fun load(): Credentials?

    fun save(credentials: Credentials)

    fun delete()
}

/** Keeps the account in memory only. Used by demo mode and by tests. */
class InMemoryCredentialStore(credentials: Credentials? = null) : CredentialStore {
    private val stored = AtomicReference(credentials)

    override fun load(): Credentials? = stored.get()

    override fun save(credentials: Credentials) {
        stored.set(credentials)
    }

    override fun delete() {
        stored.set(null)
    }
}
