package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.storage.StorageError
import java.io.File
import java.io.IOException
import java.security.ProviderException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A failed save or removal says what failed in a fixed sentence, with nothing of the account or the path. */
class CredentialStoreErrorTest {
    private val place = CredentialFolder()

    @AfterTest
    fun removeTheFolder() = place.close()

    @Test
    fun aSaveIntoAFolderThatCantBeWrittenThrowsTheStoreError() {
        // The store's folder is a file, so no folder can be made there.
        place.file.writeBytes(byteArrayOf(1))
        val store = SealedCredentialFile(File(place.file, DeviceCredentials.FILE_NAME), SoftwareKey())
        val error = assertFailsWith<CredentialStoreError> { store.save(SAMPLE_ACCOUNT) }
        assertEquals(CredentialStoreError.SAVING, error.operation)
        assertTrue(error.message.orEmpty().startsWith("Saving the paizo.com password failed: "), error.message)
        assertTrue(error.failure.endsWith("Exception"), error.failure)
        assertHidesEverything(error)
        assertEquals(error.message, FailureMessage.text(error))
    }

    @Test
    fun theStoreErrorIsAStorageErrorAndNotAnIOException() {
        val error: Throwable = CredentialStoreError.of(CredentialStoreError.SAVING, IOException("a path"))
        assertIs<StorageError>(error)
        assertFalse(IOException::class.java.isInstance(error))
        assertEquals("Saving the paizo.com password failed: IOException", error.message)
        assertEquals("Saving the paizo.com password failed: IOException", FailureMessage.text(error))
        assertNull(error.cause)
    }

    @Test
    fun aKeySourceThatThrowsGivesTheStoreErrorOnSave() {
        val store = place.store(FailingKey(ProviderException("keystore said $SAMPLE_PASSWORD")))
        val error = assertFailsWith<CredentialStoreError> { store.save(SAMPLE_ACCOUNT) }
        assertEquals("Saving the paizo.com password failed: ProviderException", error.message)
        assertHidesEverything(error)
        assertFalse(place.file.exists(), "nothing is written")
    }

    /** Otherwise nobody could sign in again: only signing out forgets the key, and nobody is signed in. */
    @Test
    fun aKeyThatRefusesToSealIsForgottenAndANewOneSealsTheAccount() {
        val key = SpoiledKey(ProviderException("keystore said $SAMPLE_PASSWORD"))
        place.store(key).save(SAMPLE_ACCOUNT)
        assertFalse(key.isSpoiled)
        assertEquals(SAMPLE_ACCOUNT, place.store(key).load())
    }

    @Test
    fun aKeySourceThatKeepsRefusingIsAskedTwiceAndNoMore() {
        var requests = 0
        val refusing = object : CredentialKey {
            override fun key(): javax.crypto.SecretKey {
                requests += 1
                throw ProviderException("no key")
            }

            override fun forget() = Unit
        }
        assertFailsWith<CredentialStoreError> { place.store(refusing).save(SAMPLE_ACCOUNT) }
        assertEquals(2, requests)
    }

    @Test
    fun aPasswordThatIsNotTextIsRefusedAndTheEarlierAccountStays() {
        val key = SoftwareKey()
        place.store(key).save(SAMPLE_ACCOUNT)
        val loneSurrogate = Credentials(SAMPLE_EMAIL, "sample-\ud83c-password")
        val error = assertFailsWith<CredentialStoreError> { place.store(key).save(loneSurrogate) }
        assertEquals(CredentialStoreError.SAVING, error.operation)
        assertEquals(0, key.forgotten, "the key is not at fault and is kept")
        assertEquals(SAMPLE_ACCOUNT, place.store(key).load())
    }

    @Test
    fun aFileThatCantBeRemovedThrowsAndKeepsTheKey() {
        // A folder with something in it stands where the file should be, and can't be removed as a file.
        place.file.mkdirs()
        File(place.file, "inside").writeBytes(byteArrayOf(1))
        val key = SoftwareKey()
        val error = assertFailsWith<CredentialStoreError> { place.store(key).delete() }
        assertEquals(CredentialStoreError.REMOVING, error.operation)
        assertTrue(error.message.orEmpty().startsWith("Removing the paizo.com password failed: "), error.message)
        assertHidesEverything(error)
        assertEquals(0, key.forgotten)
    }

    @Test
    fun twoErrorsOfTheSameFailureAreEqual() {
        val first = CredentialStoreError.of(CredentialStoreError.REMOVING, IllegalStateException())
        val second = CredentialStoreError.of(CredentialStoreError.REMOVING, IllegalStateException("other"))
        assertEquals(first, second)
        val anonymous = CredentialStoreError.of(CredentialStoreError.SAVING, object : Exception() {})
        assertTrue(anonymous.failure.isNotEmpty(), "an unnamed class is known by its full name")
    }

    private fun assertHidesEverything(error: Throwable) {
        val texts = listOf(error.message.orEmpty(), error.toString(), error.stackTraceToString())
        for (text in texts) {
            for (secret in listOf(SAMPLE_EMAIL, SAMPLE_PASSWORD, place.folder.name)) {
                assertFalse(secret in text, "the error shows $secret")
            }
        }
        assertNull(error.cause)
        assertEquals(0, error.suppressed.size)
    }
}
