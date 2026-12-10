package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The account comes back as it was saved, and the file shows nothing of it. */
class SealedCredentialFileTest {
    private val place = CredentialFolder()

    @AfterTest
    fun removeTheFolder() = place.close()

    @Test
    fun aSavedAccountLoadsAgain() {
        val store = place.store(SoftwareKey())
        store.save(SAMPLE_ACCOUNT)
        assertEquals(SAMPLE_ACCOUNT, store.load())
    }

    @Test
    fun aSecondStoreOnTheSameFileAndKeyLoadsIt() {
        val key = SoftwareKey()
        place.store(key).save(SAMPLE_ACCOUNT)
        assertEquals(SAMPLE_ACCOUNT, place.store(key).load())
    }

    @Test
    fun noFileGivesNullWithoutAskingForTheKey() {
        val key = SoftwareKey()
        assertNull(place.store(key).load())
        assertEquals(0, key.requests)
        assertFalse(place.file.exists())
    }

    @Test
    fun theFileHoldsNeitherTheEmailNorThePassword() {
        place.store(SoftwareKey()).save(SAMPLE_ACCOUNT)
        val bytes = place.bytes()
        for (charset in listOf(Charsets.UTF_8, Charsets.UTF_16BE, Charsets.UTF_16LE)) {
            for (text in listOf(SAMPLE_EMAIL, SAMPLE_PASSWORD, "player", "sample")) {
                assertFalse(contains(bytes, text.toByteArray(charset)), "$text in $charset")
            }
        }
    }

    @Test
    fun savingTheSameAccountTwiceGivesDifferentBytes() {
        val store = place.store(SoftwareKey())
        store.save(SAMPLE_ACCOUNT)
        val first = place.bytes()
        store.save(SAMPLE_ACCOUNT)
        val second = place.bytes()
        assertFalse(first.contentEquals(second))
        val iv = 2 until 2 + SealedAccount.IV_LENGTH
        assertFalse(first.sliceArray(iv).contentEquals(second.sliceArray(iv)), "a fresh IV for each save")
    }

    @Test
    fun aLaterSaveReplacesTheEarlierAccount() {
        val store = place.store(SoftwareKey())
        store.save(SAMPLE_ACCOUNT)
        val later = Credentials(SAMPLE_EMAIL, "another-sample-password")
        store.save(later)
        assertEquals(later, store.load())
        assertEquals(listOf(place.file), place.folder.listFiles()?.toList(), "no temporary file is left")
    }

    @Test
    fun unusualPasswordsComeBackExactly() {
        val passwords = listOf(
            "",
            "p\u00e4ssw\u00f6rd \u5bc6\u7801 \u043f\u0430\u0440\u043e\u043b\u044c \ud83c\udfb2",
            "a:b|c,d;e=f&g\th\ni\r\nj\u0000k\"l'm\\n",
            "\u0000\u0000\u0000\u0004",
            " leading and trailing spaces ",
            "x".repeat(4096)
        )
        val key = SoftwareKey()
        for (password in passwords) {
            val account = Credentials(SAMPLE_EMAIL, password)
            place.store(key).save(account)
            assertEquals(password, place.store(key).load()?.password, "password of length ${password.length}")
        }
        place.store(key).save(Credentials("", ""))
        assertEquals(Credentials("", ""), place.store(key).load(), "both empty")
    }

    @Test
    fun deleteThenLoadGivesNullAndTheKeyIsForgotten() {
        val key = SoftwareKey()
        val store = place.store(key)
        store.save(SAMPLE_ACCOUNT)
        store.delete()
        assertFalse(place.file.exists())
        assertEquals(1, key.forgotten)
        assertNull(store.load())
        store.delete()
        assertEquals(2, key.forgotten, "a second delete is no error and forgets again")
    }

    @Test
    fun aKeyThatCantBeForgottenIsNoErrorOnceTheFileIsGone() {
        val key = SoftwareKey()
        place.store(key).save(SAMPLE_ACCOUNT)
        place.store(FailingKey(IllegalStateException("no keystore"))).delete()
        assertFalse(place.file.exists())
    }

    @Test
    fun severalThreadsAtOnceLeaveAFileThatLoads() {
        val store = place.store(SoftwareKey())
        val accounts = (1..4).map { Credentials(SAMPLE_EMAIL, "sample-password-$it") }
        val threads = Executors.newFixedThreadPool(accounts.size)
        val start = CountDownLatch(1)
        val seen = ConcurrentLinkedQueue<Credentials?>()
        val work = accounts.map { account ->
            threads.submit {
                start.await()
                repeat(ROUNDS) {
                    store.save(account)
                    seen.add(store.load())
                }
            }
        }
        start.countDown()
        work.forEach { it.get(1, TimeUnit.MINUTES) }
        threads.shutdown()
        assertEquals(accounts.size * ROUNDS, seen.size)
        assertTrue(seen.all { it in accounts }, "every load during the saves gives a whole account")
        assertTrue(store.load() in accounts)
        assertEquals(listOf(place.file), place.folder.listFiles()?.toList())
    }

    @Test
    fun theStoreAndTheKeyShowNothingOfTheAccount() {
        val store = place.store(SoftwareKey())
        store.save(SAMPLE_ACCOUNT)
        for (text in listOf(store.toString(), KeystoreCredentialKey("sample-alias").toString())) {
            assertFalse(SAMPLE_EMAIL in text || SAMPLE_PASSWORD in text || place.folder.path in text, text)
        }
        assertNotNull(store.load())
    }

    @Test
    fun theFactoryNamesTheFileInTheGivenFolder() {
        val store = DeviceCredentials.store(place.folder)
        assertEquals("SealedCredentialFile", store.toString())
        assertEquals(0, place.folder.listFiles()?.size, "making the store writes nothing")
    }

    private fun contains(bytes: ByteArray, part: ByteArray): Boolean =
        (0..bytes.size - part.size).any { start -> part.indices.all { bytes[start + it] == part[it] } }

    private companion object {
        const val ROUNDS = 25
    }
}
