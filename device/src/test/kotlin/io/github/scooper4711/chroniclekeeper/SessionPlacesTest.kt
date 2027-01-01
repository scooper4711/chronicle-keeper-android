package io.github.scooper4711.chroniclekeeper

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Where the app's session keeps its files and where a request may carry the password. */
class SessionPlacesTest {
    private val files = File("files")

    @Test
    fun onlyPaizoGetsARequestBody() {
        assertEquals(setOf("paizo.com"), SessionPlaces.bodyHosts)
    }

    @Test
    fun theAccountLivesInAFolderOfItsOwnUnderTheFilesFolder() {
        assertEquals(File(files, "Account"), SessionPlaces.accountFolder(files))
    }

    @Test
    fun thePortraitsLiveInTheAccountsFolder() {
        assertEquals(File(File(files, "Account"), "Portraits"), SessionPlaces.portraits(files).folder)
    }

    @Test
    fun theDemosPortraitsLiveInTheCacheFolder() {
        assertEquals(File(files, "DemoPortraits"), SessionPlaces.demoPortraits(files).folder)
    }
}
