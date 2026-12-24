package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.tabletopkit.files.StorageError
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A failed save or load is told as itself, never as a connection that failed. */
class StorageFailureMessageTest {
    @Test
    fun aStorageErrorIsToldWithItsOperationAndItsReason() {
        val error = RepositoryError("Saving your settings", "it was saved by a newer version of the app")
        assertEquals(
            "Saving your settings failed: it was saved by a newer version of the app", FailureMessage.text(error)
        )
        val portrait = PortraitError("Removing the portrait x.png", "the file can't be removed (AccessDeniedException)")
        assertEquals(portrait.message, FailureMessage.text(portrait))
    }

    @Test
    fun aStorageErrorIsNotASiteChangeNorAConnectionProblem() {
        val error = RepositoryError("Loading your settings", "it can't be read (SerializationException)")
        assertFalse(FailureMessage.isSiteChange(error))
        assertFalse(FailureMessage.text(error).contains("internet"))
        assertFalse(IOException::class.java.isAssignableFrom(error.javaClass))
    }

    @Test
    fun aConnectionProblemIsStillToldAsOne() {
        val offline = ConnectionError(ConnectionError.Code.NotConnectedToInternet)
        assertTrue(FailureMessage.text(offline).contains("not connected"))
        assertTrue(FailureMessage.text(IOException("disk full")).isNotEmpty())
    }

    @Test
    fun errorsOfTheSameOperationAndFailureAreEqual() {
        assertEquals(RepositoryError("A", "b"), RepositoryError("A", "b"))
        assertEquals(RepositoryError("A", "b").hashCode(), RepositoryError("A", "b").hashCode())
        assertFalse(RepositoryError("A", "b") == RepositoryError("A", "c"))
        assertFalse(RepositoryError("A", "b") == PortraitError("A", "b"))
        assertFalse(RepositoryError("A", "b").equals(null))
    }

    @Test
    fun aFailureNamesItsClassNotItsMessage() {
        val message = "/private/path/of/the/user"
        val described = StorageError.describe("the file can't be read", IOException(message))
        assertEquals("the file can't be read (IOException)", described)
        val anonymous = object : Exception(message) {}
        assertTrue(StorageError.describe("it failed", anonymous).startsWith("it failed ("))
        assertFalse(StorageError.describe("it failed", anonymous).contains(message))
    }
}
