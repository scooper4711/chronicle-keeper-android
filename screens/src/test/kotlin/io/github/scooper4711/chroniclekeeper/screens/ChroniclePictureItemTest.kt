package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Take a Picture" in the chronicle sheet's menu: beside "Attach PDF", and only on a device with a camera app. */
class ChroniclePictureItemTest {
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val valeria = roster.characters.first { it.id == "123456-2001" }
    private val withoutSheet = ChronicleSheetState.of(valeria.sessions.last().session, valeria, SheetParts(file = null))
    private val withSheet =
        ChronicleSheetState.of(valeria.sessions.first().session, valeria, SheetParts(file = File("sheet.pdf")))

    @Test
    fun aSessionWithoutASheetOffersAPictureBesideThePdfWhenThereIsACamera() {
        assertEquals(
            listOf(ChronicleItem.AttachPdf, ChronicleItem.TakePicture), withoutSheet.itemsFor(hasCamera = true)
        )
        assertEquals("Take a Picture\u2026", ChronicleItem.TakePicture.title)
    }

    @Test
    fun withoutACameraTheMenuIsAsItWas() {
        assertEquals(withoutSheet.items, withoutSheet.itemsFor(hasCamera = false))
        assertEquals(listOf(ChronicleItem.AttachPdf), withoutSheet.itemsFor(hasCamera = false))
    }

    @Test
    fun aSheetForASessionThatIsntListedYetIsAddedTheSameWays() {
        assertEquals(withoutSheet.itemsFor(hasCamera = true), ChronicleItem.adding(hasCamera = true))
        assertEquals(withoutSheet.itemsFor(hasCamera = false), ChronicleItem.adding(hasCamera = false))
    }

    @Test
    fun aSessionThatHasASheetOffersNoPictureWhateverTheCamera() {
        assertEquals(withSheet.items, withSheet.itemsFor(hasCamera = true))
    }

    @Test
    fun aPictureThatMakesNoPdfAndAMissingCameraAreSaidLikeAnyFailedChange() {
        assertEquals(
            "Keeping the chronicle sheet failed: the picture couldn't be made into a PDF",
            PageFailure.PictureNotKept.error().message
        )
        assertEquals(
            "Taking the picture of the chronicle sheet failed: no camera app answered",
            PageFailure.NoCamera.error().message
        )
    }
}
