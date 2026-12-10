package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** The made-up test account. */
internal const val SAMPLE_EMAIL = "player@example.com"
internal const val SAMPLE_PASSWORD = "sample-password"
internal val SAMPLE_ACCOUNT = Credentials(SAMPLE_EMAIL, SAMPLE_PASSWORD)

/** A software AES-256 key standing in for the Keystore's: made on first use, made anew after `forget`. */
internal class SoftwareKey : CredentialKey {
    private var current: SecretKey? = null
    var requests = 0
        private set
    var forgotten = 0
        private set

    override fun key(): SecretKey {
        requests += 1
        return current ?: newKey().also { current = it }
    }

    override fun forget() {
        forgotten += 1
        current = null
    }

    companion object {
        fun newKey(bits: Int = 256): SecretKey = KeyGenerator.getInstance("AES").apply { init(bits) }.generateKey()
    }
}

/** A key the source can't use until it is forgotten, as a Keystore's can be after a system update. */
internal class SpoiledKey(private val failure: Exception) : CredentialKey {
    private val fresh = SoftwareKey()
    var isSpoiled = true
        private set

    override fun key(): SecretKey = if (isSpoiled) throw failure else fresh.key()

    override fun forget() {
        isSpoiled = false
        fresh.forget()
    }
}

/** A key source whose every call throws `failure`. */
internal class FailingKey(private val failure: Exception) : CredentialKey {
    override fun key(): SecretKey = throw failure

    override fun forget() = throw failure
}

/** A folder of its own for one test, removed by `close`. */
internal class CredentialFolder : AutoCloseable {
    val folder: File = Files.createTempDirectory("credentials").toFile()
    val file = File(folder, DeviceCredentials.FILE_NAME)

    fun store(source: CredentialKey): SealedCredentialFile = SealedCredentialFile(file, source)

    fun bytes(): ByteArray = file.readBytes()

    override fun close() {
        folder.walkBottomUp().forEach { it.setWritable(true); it.setReadable(true); it.delete() }
    }
}
