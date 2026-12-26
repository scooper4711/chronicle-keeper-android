package io.github.scooper4711.chroniclekeeper.levelnotice

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.setCreditTiming
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** When the notice comes: once on each device. Ported from the Swift's `LevelNoticeKeeperTests`. */
class LevelNoticeKeeperTest {
    @TempDir
    lateinit var folder: File

    private class Memory : LevelNoticeMark {
        override var isSet = false
            private set

        override fun set() {
            isSet = true
        }
    }

    private val memory = Memory()

    private fun keeper(isNewInstall: Boolean = false) = LevelNoticeKeeper(memory, isNewInstall)

    private fun CoroutineScope.store(repository: CharacterRepository): CharacterStore =
        CharacterStore(repository, this, { error("Nothing is fetched here") }).also { it.load() }

    private fun CoroutineScope.store(account: AccountSnapshot = DemoLevelNotice.snapshot()): CharacterStore =
        store(InMemoryCharacterRepository().also { it.saveSnapshot(account) })

    @Test
    fun itComesUntilItWasOnTheScreen() = storeTest { scope ->
        val first = keeper()
        val store = scope.store()
        assertEquals(listOf("Pip Underbough"), first.notice(store)?.characters?.map { it.name })
        assertFalse(memory.isSet)
        assertNotNull(first.notice(store))
        first.appeared()
        assertTrue(memory.isSet)
        assertNull(first.notice(store))
        assertFalse(keeper().isDue)
    }

    @Test
    fun withNothingToListItIsDoneAtOnce() = storeTest { scope ->
        assertNull(keeper().notice(scope.store(DemoAccount.snapshot())))
        assertTrue(memory.isSet)
    }

    @Test
    fun aNewInstallShowsNothing() = storeTest { scope ->
        assertNull(keeper(isNewInstall = true).notice(scope.store()))
        assertTrue(memory.isSet)
    }

    @Test
    fun withoutAnAccountItWaits() = storeTest { scope ->
        assertNull(keeper().notice(scope.store(InMemoryCharacterRepository())))
        assertFalse(memory.isSet)
    }

    /** The port's own: signed in for the first time, the first reading failed, and the app was started again. */
    @Test
    fun aFirstReadingAfterLaunchShowsNothing() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val store = scope.store(repository)
        val keeper = LevelNoticeKeeper.atLaunch(store, memory)
        repository.saveSnapshot(DemoLevelNotice.snapshot())
        store.load()
        assertNotNull(store.lastRefresh.value)
        assertNull(keeper.notice(store))
        assertTrue(memory.isSet)
    }

    /** The port's own: the account's file is there and can't be read, so these numbers were shown before. */
    @Test
    fun anUnreadableAccountIsNoNewInstall() = storeTest { scope ->
        val repository = FileCharacterRepository(folder)
        repository.saveSnapshot(DemoLevelNotice.snapshot())
        for (file in repository.directory.listFiles().orEmpty().filter { it.isFile }) file.writeText("not JSON")
        val store = scope.store(repository)
        val keeper = LevelNoticeKeeper.atLaunch(store, memory)
        repository.saveSnapshot(DemoLevelNotice.snapshot())
        store.load()
        assertNotNull(keeper.notice(store))
    }

    /** Back in the list after a choice, the session is gone from it, and an empty list says so. */
    @Test
    fun aSessionThePlayerLetsCountLeavesTheList() = storeTest { scope ->
        val store = scope.store()
        val key = DemoLevelNotice.session.keyWithinCharacter
        store.update(DemoLevelNotice.CHARACTER) {
            it.copy(wealth = it.wealth.setCreditTiming(CreditTiming.WhenPlayed, key))
        }
        val notice = LevelNotice.of(store)
        assertTrue(notice.isEmpty && LevelNoticeText.advice(notice).isEmpty())
        assertEquals("Nothing Left to Check", LevelNoticeText.title(notice))
        assertEquals("Every session here counts as it did before.", LevelNoticeText.introduction(notice))
    }

    /** The player's choices are missing then, so the comparison would be wrong. */
    @Test
    fun withoutTheSettingsItWaitsForAnotherLaunch() = storeTest { scope ->
        val repository = FileCharacterRepository(folder)
        repository.saveSnapshot(DemoLevelNotice.snapshot())
        repository.saveSettings(mapOf(DemoLevelNotice.CHARACTER to CharacterSettings()))
        File(repository.directory, "wealth.json").writeText("not JSON")
        val store = scope.store(repository)
        assertFalse(store.canSaveSettings.value)
        assertNotNull(store.lastRefresh.value)
        assertNull(keeper().notice(store))
        assertFalse(memory.isSet)
    }
}
