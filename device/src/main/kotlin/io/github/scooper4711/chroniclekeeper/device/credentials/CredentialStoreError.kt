package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.chroniclekeeper.record.storage.StorageError

/**
 * Saving or removing the paizo.com account failed. The Swift's `KeychainError`, for the sealed file.
 *
 * The failure is the class of what went wrong, never its message, and that exception is not kept as the cause: a
 * library's message can hold a path, and nothing of the account may reach a log through a stack trace. A
 * `StorageError`, not an `IOException`, so `FailureMessage.text` never shows it as a lost connection.
 */
class CredentialStoreError private constructor(operation: String, failure: String) :
    StorageError(operation, failure) {
    companion object {
        const val SAVING = "Saving the paizo.com password"
        const val REMOVING = "Removing the paizo.com password"

        /** The error for `operation`, naming only the class of `error`. */
        fun of(operation: String, error: Throwable): CredentialStoreError {
            val kind = error.javaClass
            return CredentialStoreError(operation, kind.simpleName.ifEmpty { kind.name })
        }
    }
}
