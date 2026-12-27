package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PortraitPlacesTest {
    private val own = PortraitStore(File("Account/Portraits"))
    private val demo = PortraitStore(File("cache/DemoPortraits"))

    @Test
    fun theDemoShowsItsOwnPicturesAndEveryOtherModeTheUsers() {
        val places = PortraitPlaces(own, demo) { null }
        assertEquals(demo, places.of(AccountSession.Mode.Demo))
        assertEquals(own, places.of(AccountSession.Mode.SignedOut))
    }

    @Test
    fun oneFolderForBothIsRefusedSoClearingTheDemoCantEmptyTheUsers() {
        assertFailsWith<IllegalArgumentException> {
            PortraitPlaces(own, PortraitStore(File("Account/Portraits"))) { null }
        }
    }
}
