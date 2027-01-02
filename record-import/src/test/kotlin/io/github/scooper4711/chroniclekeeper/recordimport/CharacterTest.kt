package io.github.scooper4711.chroniclekeeper.recordimport

import kotlin.test.Test
import kotlin.test.assertEquals

class CharacterTest {
    private fun outcome(character: String): LineOutcome =
        ImportTrip().preview(ImportFixture.file("Character,Item\n$character,Longsword")).outcomes.single()

    @Test
    fun aCharacterIsFoundByNumberOrName() {
        for (text in listOf("123456-2001", "123456\u20132001", "2001", "valeria  STONEBROOK")) {
            assertEquals(LineOutcome.Adds, outcome(text), text)
        }
    }

    @Test
    fun whatFitsNoneOrTwoWaits() {
        assertEquals(waits(WaitReason.SeveralCharacters("Pip Underbough")), outcome("Pip Underbough"))
        assertEquals(waits(WaitReason.UnknownCharacter("Nobody")), outcome("Nobody"))
        assertEquals(waits(WaitReason.UnknownCharacter("123456-2009")), outcome("123456-2009"))
        assertEquals(waits(WaitReason.Missing("Character")), outcome(""))
    }

    @Test
    fun anotherPlayersNumberIsRefusedWhateverTheAnswer() {
        val trip = ImportTrip()
        val file = ImportFixture.file("Character,Item\n654321-2001,Longsword\nPip Underbough,Longsword")
        val chosen = mapOf("654321-2001" to ImportFixture.VALERIA, "Pip Underbough" to ImportFixture.PIP)
        trip.answerFile(file) { it.copy(characters = chosen) }
        val preview = trip.preview(file)
        val refused = LineOutcome.Refused(LineRefusal.AnotherPlayer("654321-2001"))
        assertEquals(listOf(refused, LineOutcome.Adds), preview.outcomes)
        assertEquals(listOf(ImportFixture.PIP), preview.changes.map { it.character })
    }
}
