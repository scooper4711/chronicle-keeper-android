package io.github.scooper4711.chroniclekeeper.files

import io.github.scooper4711.chroniclekeeper.device.image.PortraitPng
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.PageFailure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Makes a picture the user picked, pasted or dropped into a character's portrait (`CharacterHeader.savePortrait`):
 * cuts it to a PNG of 512 pixels, off the main thread, and hands it to the page's screen, or tells why it can't.
 */
class PortraitImport(private val screen: CharacterPageScreen) {
    suspend fun save(characterNumber: String, picked: PickedBytes) {
        when (picked) {
            is PickedBytes.Bytes -> keep(characterNumber, picked.data)
            PickedBytes.Unreadable -> screen.reportFailure(PageFailure.PictureUnreadable)
            PickedBytes.TooLarge -> screen.reportFailure(PageFailure.TooLarge, "picture")
        }
    }

    private suspend fun keep(characterNumber: String, picture: ByteArray) {
        val png = withContext(Dispatchers.Default) { PortraitPng.scaled(picture) }
        if (png == null) screen.reportFailure(PageFailure.NotAnImage, characterNumber)
        else screen.savePortrait(characterNumber, png)
    }
}
