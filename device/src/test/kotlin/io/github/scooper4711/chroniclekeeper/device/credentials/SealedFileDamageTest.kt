package io.github.scooper4711.chroniclekeeper.device.credentials

import java.security.InvalidKeyException
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Whatever is wrong with the file or the key, `load` gives null, throws nothing and leaves the file as it is. */
class SealedFileDamageTest {
    private val place = CredentialFolder()
    private val key = SoftwareKey()

    @AfterTest
    fun removeTheFolder() = place.close()

    @Test
    fun anEmptyFileGivesNull() {
        place.file.writeBytes(ByteArray(0))
        assertNothingLoads("empty")
        assertEquals(0, key.requests, "the key isn't asked for a file of no layout")
    }

    @Test
    fun everyCutOffFileGivesNull() {
        val whole = saved()
        for (length in whole.indices) {
            place.file.writeBytes(whole.copyOf(length))
            assertNothingLoads("cut to $length of ${whole.size}")
        }
    }

    @Test
    fun aFileWithAByteChangedGivesNull() {
        val whole = saved()
        // Every place: the version, the IV's length, the IV, the sealed account and its tag.
        for (index in whole.indices) {
            for (flip in listOf(0x01, 0x80)) {
                val changed = whole.copyOf()
                changed[index] = (changed[index].toInt() xor flip).toByte()
                place.file.writeBytes(changed)
                assertNothingLoads("byte $index changed by $flip")
            }
        }
    }

    @Test
    fun aFileWithAByteAddedGivesNull() {
        place.file.writeBytes(saved() + 0)
        assertNothingLoads("one byte more")
    }

    @Test
    fun anotherVersionGivesNullWithoutAskingForTheKey() {
        val whole = saved()
        val before = key.requests
        for (version in listOf(0, 2, 0x7f, 0xff)) {
            place.file.writeBytes(whole.copyOf().also { it[0] = version.toByte() })
            assertNothingLoads("version $version")
        }
        assertEquals(before, key.requests)
    }

    @Test
    fun anotherKeyGivesNull() {
        place.store(SoftwareKey()).save(SAMPLE_ACCOUNT)
        assertNothingLoads("another 256-bit key")
        val shorter = object : CredentialKey {
            override fun key(): SecretKey = SoftwareKey.newKey(bits = 128)
            override fun forget() = Unit
        }
        assertNull(place.store(shorter).load(), "a 128-bit key")
    }

    @Test
    fun aFileSealedForAnotherPurposeGivesNull() {
        place.file.writeBytes(sealedByHand("another purpose".toByteArray()))
        assertNothingLoads("another purpose")
    }

    @Test
    fun aFileSealedByHandToTheLayoutLoads() {
        place.file.writeBytes(sealedByHand(SealedAccount.PURPOSE))
        assertEquals(SAMPLE_ACCOUNT, place.store(key).load())
    }

    @Test
    fun aFileTooLargeToBeOursGivesNull() {
        place.file.writeBytes(ByteArray(SealedAccount.LARGEST_FILE.toInt() + 1) { 1 })
        assertNothingLoads("too large")
        assertEquals(0, key.requests)
    }

    @Test
    fun aFolderInPlaceOfTheFileGivesNull() {
        place.file.mkdirs()
        assertNull(place.store(key).load())
    }

    @Test
    fun aFileThatCantBeReadGivesNull() {
        saved()
        place.file.setReadable(false)
        // Someone who may read every file (a superuser) reads it anyway; then there is nothing to test.
        if (!place.file.canRead()) assertNull(place.store(key).load())
    }

    @Test
    fun aKeySourceThatThrowsGivesNull() {
        saved()
        val failures = listOf(InvalidKeyException("gone"), ProviderException("keystore"), IllegalStateException())
        for (failure in failures) {
            assertNull(place.store(FailingKey(failure)).load(), failure.javaClass.simpleName)
        }
    }

    /** Version 1, the IV's length, the IV, the sealed account; `purpose` and the header are the associated data. */
    private fun sealedByHand(purpose: ByteArray): ByteArray {
        val header = byteArrayOf(1, 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key.key())
        cipher.updateAAD(purpose + header)
        return header + cipher.iv + cipher.doFinal(AccountText.encode(SAMPLE_ACCOUNT))
    }

    private fun saved(): ByteArray {
        place.store(key).save(SAMPLE_ACCOUNT)
        return place.bytes()
    }

    /** `load` gives null, and the file is exactly as it was: nothing was written, renamed or removed. */
    private fun assertNothingLoads(case: String) {
        val before = place.bytes()
        val files = place.folder.list()?.sorted()
        assertNull(place.store(key).load(), case)
        assertContentEquals(before, place.bytes(), case)
        assertEquals(files, place.folder.list()?.sorted(), case)
    }
}
