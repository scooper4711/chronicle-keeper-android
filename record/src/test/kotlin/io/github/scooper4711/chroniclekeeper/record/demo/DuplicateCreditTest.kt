package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals

class DuplicateCreditTest {
    @Test
    fun theDemoShowsADuplicate() {
        val roster = CharacterRoster(DemoAccount.characters, DemoAccount.sessions)
        val pip = roster.characters.first { it.name == "Pip Underbough" }
        assertEquals(
            listOf("#6-02: The Lantern Fair"),
            pip.sessions.filter { !it.counts }.map { it.session.adventure.title }
        )
    }
}
