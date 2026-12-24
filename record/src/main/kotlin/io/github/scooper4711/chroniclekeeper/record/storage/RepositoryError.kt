package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.tabletopkit.files.StorageError

/**
 * What went wrong reading or writing the app's files.
 *
 * `isFromNewerVersion` is true when a file was written by a newer version of the app, so the store can tell that from
 * a damaged file. Either way the file is left as it is.
 */
class RepositoryError(
    operation: String,
    failure: String,
    val isFromNewerVersion: Boolean = false
) : StorageError(operation, failure)

/** What went wrong saving or removing a portrait. */
class PortraitError(operation: String, failure: String) : StorageError(operation, failure)
