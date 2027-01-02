package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.tabletopkit.files.AtomicFile
import io.github.scooper4711.tabletopkit.files.StorageError
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer

/** Where the app keeps what it has read from the site and what the user has added to it. */
interface CharacterRepository {
    /** The last refresh, or null before the first one. */
    fun loadSnapshot(): AccountSnapshot?

    fun saveSnapshot(snapshot: AccountSnapshot)

    /** The user's data keyed by character number; empty before the user has changed anything. */
    fun loadSettings(): Map<String, CharacterSettings>

    fun saveSettings(settings: Map<String, CharacterSettings>)

    /**
     * Forgets the site data, as when signing out. The user's own data stays, and so do the reward lists, which hold
     * nothing of the account.
     */
    fun deleteSnapshot()

    /** The free reward lists as last read, or null before the first reading. */
    fun loadRewardCatalog(): RewardCatalog?

    fun saveRewardCatalog(catalog: RewardCatalog)

    /**
     * The player's Organized Play ID card, trimmed, or null before the first refresh that read one. It is site data:
     * `deleteSnapshot` forgets it too.
     */
    fun loadCard(): ByteArray?

    fun saveCard(pdf: ByteArray)

    /** The folder the files are in; null for a repository that keeps nothing on disk. */
    val folder: File?

    /** The files `saveSettings` writes, in its order; none for a repository that keeps nothing on disk. */
    val recordFiles: List<File>
}

/**
 * Keeps files in one folder: `account.json` and the ID card's `card.pdf` (site data, replaced on every refresh), and
 * `settings.json` and `wealth.json` (user data), so a refresh never touches the user's edits. The ledger has a file
 * of its own so an older version, which rewrites `settings.json` with only the fields it knows, leaves it alone.
 *
 * Every JSON file is a `SavedFileFormat` file, written atomically. **A file of the user's own data that this build
 * can't read (a newer version wrote it, or it is damaged) is never written over**: saving the settings looks at both
 * of their files first, and throws without touching either. The site's data (`account.json`, `rewards.json`) is a copy
 * of what paizo.com says and is replaced by the next reading.
 *
 * Unlike the Swift, there is no `standard()`: the app module passes the folder, inside the app's files folder.
 */
class FileCharacterRepository(val directory: File) : CharacterRepository {
    override val folder: File get() = directory

    override val recordFiles: List<File> get() = listOf(WEALTH_FILE, SETTINGS_FILE).map { File(directory, it) }

    override fun loadSnapshot(): AccountSnapshot? =
        read(AccountSnapshot.serializer(), ACCOUNT_FILE, "Loading the saved account")

    override fun saveSnapshot(snapshot: AccountSnapshot) {
        write(AccountSnapshot.serializer(), snapshot, ACCOUNT_FILE, "Saving the account")
    }

    override fun loadSettings(): Map<String, CharacterSettings> {
        val settings = read(settingsSerializer, SETTINGS_FILE, "Loading your settings").orEmpty()
        val wealth = read(wealthSerializer, WEALTH_FILE, "Loading your gold and purchases").orEmpty()
        val withLedgers = settings.toMutableMap()
        for ((number, ledger) in wealth) {
            withLedgers[number] = (withLedgers[number] ?: CharacterSettings()).copy(wealth = ledger)
        }
        return withLedgers
    }

    override fun saveSettings(settings: Map<String, CharacterSettings>) {
        val wealth = settings.filterValues { !it.wealth.isEmpty }.mapValues { it.value.wealth }
        // Both files are looked at before either is written, so a refusal leaves both as they were.
        keepUnreadable(wealthSerializer, WEALTH_FILE, SAVING_WEALTH)
        keepUnreadable(settingsSerializer, SETTINGS_FILE, SAVING_SETTINGS)
        write(wealthSerializer, wealth, WEALTH_FILE, SAVING_WEALTH)
        write(settingsSerializer, settings, SETTINGS_FILE, SAVING_SETTINGS)
    }

    override fun loadRewardCatalog(): RewardCatalog? =
        read(RewardCatalog.serializer(), REWARDS_FILE, "Loading the reward lists")

    override fun saveRewardCatalog(catalog: RewardCatalog) {
        write(RewardCatalog.serializer(), catalog, REWARDS_FILE, "Saving the reward lists")
    }

    override fun loadCard(): ByteArray? {
        val file = File(directory, CARD_FILE)
        if (!file.exists()) return null
        try {
            return file.readBytes()
        } catch (error: IOException) {
            throw RepositoryError("Loading your ID card", StorageError.describe("the file can't be read", error))
        }
    }

    override fun saveCard(pdf: ByteArray) {
        try {
            AtomicFile.write(File(directory, CARD_FILE), pdf)
        } catch (error: IOException) {
            throw RepositoryError("Saving your ID card", StorageError.describe("the file can't be written", error))
        }
    }

    /**
     * Removes every file of site data it can, then reports the first it couldn't: one stuck file mustn't keep the
     * card, with the player's name and email address, behind.
     */
    override fun deleteSnapshot() {
        var failure: IOException? = null
        for (name in listOf(ACCOUNT_FILE, CARD_FILE)) {
            val file = File(directory, name)
            if (!file.exists()) continue
            try {
                Files.delete(file.toPath())
            } catch (error: IOException) {
                failure = failure ?: error
            }
        }
        failure?.let {
            throw RepositoryError("Forgetting the account", StorageError.describe("a file can't be removed", it))
        }
    }

    private fun <T> read(serializer: KSerializer<T>, name: String, operation: String): T? {
        val file = File(directory, name)
        if (!file.exists()) return null
        try {
            return SavedFileFormat.decode(serializer, file.readBytes())
        } catch (error: SavedFileError) {
            throw RepositoryError(operation, error.reason, error.isFromNewerVersion)
        } catch (error: IOException) {
            throw RepositoryError(operation, StorageError.describe("the file can't be read", error))
        }
    }

    private fun <T> write(serializer: KSerializer<T>, value: T, name: String, operation: String) {
        val text = SavedFileFormat.encode(serializer, value)
        try {
            AtomicFile.write(File(directory, name), text.toByteArray(Charsets.UTF_8))
        } catch (error: IOException) {
            throw RepositoryError(operation, StorageError.describe("the file can't be written", error))
        }
    }

    /**
     * Throws, before anything is written, when the file holds the user's data and this build can't read it: saving
     * what the app holds would replace it for good. A missing file is fine.
     */
    private fun <T> keepUnreadable(serializer: KSerializer<T>, name: String, operation: String) {
        try {
            read(serializer, name, operation)
        } catch (error: RepositoryError) {
            throw RepositoryError(operation, "${error.failure}; $name stays as it is", error.isFromNewerVersion)
        }
    }

    private companion object {
        const val ACCOUNT_FILE = "account.json"
        const val SETTINGS_FILE = "settings.json"
        const val WEALTH_FILE = "wealth.json"
        const val REWARDS_FILE = "rewards.json"
        const val CARD_FILE = "card.pdf"
        const val SAVING_WEALTH = "Saving your gold and purchases"
        const val SAVING_SETTINGS = "Saving your settings"

        val settingsSerializer = SortedMapSerializer(String.serializer(), CharacterSettings.serializer())
        val wealthSerializer = SortedMapSerializer(String.serializer(), CharacterWealth.serializer())
    }
}

/** Keeps everything in memory. Used by demo mode and by tests. Every call takes the lock, as the Swift's does. */
class InMemoryCharacterRepository(settings: Map<String, CharacterSettings> = emptyMap()) : CharacterRepository {
    private val lock = Any()
    private var snapshot: AccountSnapshot? = null
    private var settings: Map<String, CharacterSettings> = settings
    private var rewards: RewardCatalog? = null
    private var card: ByteArray? = null

    override val folder: File? get() = null

    override val recordFiles: List<File> get() = emptyList()

    override fun loadSnapshot(): AccountSnapshot? = synchronized(lock) { snapshot }

    override fun saveSnapshot(snapshot: AccountSnapshot) = synchronized(lock) { this.snapshot = snapshot }

    override fun loadSettings(): Map<String, CharacterSettings> = synchronized(lock) { settings }

    override fun saveSettings(settings: Map<String, CharacterSettings>) = synchronized(lock) {
        this.settings = settings
    }

    override fun deleteSnapshot() = synchronized(lock) {
        snapshot = null
        card = null
    }

    override fun loadRewardCatalog(): RewardCatalog? = synchronized(lock) { rewards }

    override fun saveRewardCatalog(catalog: RewardCatalog) = synchronized(lock) { rewards = catalog }

    override fun loadCard(): ByteArray? = synchronized(lock) { card?.copyOf() }

    override fun saveCard(pdf: ByteArray) = synchronized(lock) { card = pdf.copyOf() }
}
