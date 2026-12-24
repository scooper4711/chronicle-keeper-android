package io.github.scooper4711.chroniclekeeper.device.credentials

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.android.KeystoreCredentialKey
import java.io.File
import java.security.KeyStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The credential store with a real key in the Android Keystore, under an alias and in a folder of the test's own, so
 * the app's own account is never touched.
 */
@RunWith(AndroidJUnit4::class)
class PaizoAccountDeviceTest {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "credentials-test")
    private val account = Credentials(email = "player@example.com", password = "sample-password")

    @After
    fun removeTheFileAndTheKey() {
        folder.deleteRecursively()
        val keys = keyStore()
        if (keys.containsAlias(ALIAS)) keys.deleteEntry(ALIAS)
    }

    @Test
    fun aNewStoreOnTheSameFolderLoadsTheSavedAccount() {
        PaizoAccount.store(folder, ALIAS).save(account)
        assertEquals(account, PaizoAccount.store(folder, ALIAS).load())
    }

    @Test
    fun theFileHoldsNeitherTheEmailNorThePassword() {
        PaizoAccount.store(folder, ALIAS).save(account)
        val bytes = File(folder, PaizoAccount.FILE_NAME).readBytes()
        assertFalse(contains(bytes, account.email.toByteArray(Charsets.UTF_8)))
        assertFalse(contains(bytes, account.password.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun deletingForgetsTheAccountAndTheKey() {
        val store = PaizoAccount.store(folder, ALIAS)
        store.save(account)
        assertTrue(keyStore().containsAlias(ALIAS))
        store.delete()
        assertNull(PaizoAccount.store(folder, ALIAS).load())
        assertFalse(keyStore().containsAlias(ALIAS))
    }

    @Test
    fun aKeyRemovedBehindTheStoresBackLoadsNothingAndANewSaveLoadsAgain() {
        PaizoAccount.store(folder, ALIAS).save(account)
        keyStore().deleteEntry(ALIAS)
        assertTrue(File(folder, PaizoAccount.FILE_NAME).exists())
        val store = PaizoAccount.store(folder, ALIAS)
        assertNull(store.load())
        store.save(account)
        assertEquals(account, PaizoAccount.store(folder, ALIAS).load())
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(KeystoreCredentialKey.PROVIDER).apply { load(null) }

    private fun contains(bytes: ByteArray, part: ByteArray): Boolean =
        (0..bytes.size - part.size).any { start -> part.indices.all { bytes[start + it] == part[it] } }

    private companion object {
        const val ALIAS = "test-chronicle-keeper.credentials"
    }
}
