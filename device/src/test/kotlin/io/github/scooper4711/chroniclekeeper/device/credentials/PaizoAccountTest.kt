package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.tabletopkit.accounts.AccountPurpose
import io.github.scooper4711.tabletopkit.accounts.CredentialKey
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.SealedCredentialFile
import java.io.File
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.jupiter.api.io.TempDir

/** The names an account is kept under. A changed one would sign out everyone who updates. */
class PaizoAccountTest {
    @TempDir
    lateinit var folder: File

    @Test
    fun theNamesStayAsTheyWereWhenFirstReleased() {
        assertEquals("paizo-account.sealed", PaizoAccount.FILE_NAME)
        assertEquals("paizo-account.refused", PaizoAccount.REFUSAL_NAME)
        assertEquals("chronicle-keeper.paizo-account", PaizoAccount.KEY_ALIAS)
        assertEquals("io.github.scooper4711.chroniclekeeper: paizo.com account", PaizoAccount.PURPOSE)
    }

    /**
     * The bytes were made by the app's own code before it moved to the kit (03c7f3e), with a made-up account and the
     * key below. Never make them again with the kit's code: that would only prove that the kit agrees with itself.
     */
    @Test
    fun aFileSealedBeforeTheMoveToTheKitOpens() {
        val file = File(folder, PaizoAccount.FILE_NAME)
        file.writeBytes(SEALED.chunked(2).map { it.toInt(16).toByte() }.toByteArray())
        val store = SealedCredentialFile(file, FixedKey, AccountPurpose(PaizoAccount.PURPOSE, "the paizo.com password"))
        assertEquals(Credentials("player@example.com", "sample-password"), store.load())
    }

    /** The bytes 0 to 31, in place of the Keystore's key, which no test on this side of a device can have. */
    private object FixedKey : CredentialKey {
        override fun key(): SecretKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

        override fun forget() = Unit
    }

    private companion object {
        const val SEALED = "010c7e7d51f059b23412205e8d8ba244cbf575aaac25bcfe4ea69b4f189a1feafaea574c" +
            "b0e94dd2627c3786bfa4a359cd43f9b6efc99a28f8570c7cd7724d7fa26754eab27ae3"
    }
}
