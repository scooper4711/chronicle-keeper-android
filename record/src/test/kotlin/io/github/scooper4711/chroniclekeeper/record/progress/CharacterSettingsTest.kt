package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CharacterSettingsTest {
    @Test
    fun characterSheetURL() {
        val cases = listOf(
            "https://pathbuilder2e.com/launch.html?build=123" to true,
            "  https://app.demiplane.com/nexus/pathfinder2e/character-sheet/abc " to true,
            "file:///Users/someone/sheet.pdf" to true,
            "javascript:alert(1)" to false,
            "" to false
        )
        for ((link, isOpenable) in cases) {
            val settings = CharacterSettings(characterSheetLink = link)
            assertEquals(isOpenable, settings.characterSheetURL != null, "link \"$link\"")
        }
    }

    @Test
    fun decodesWithAllFields() {
        val settings = CharacterSettings(
            defaultTrack = Track.Slow, startingLevel = 5, portraitFileName = "123456-2001.png"
        )
        val saved = SavedFormat.json.encodeToString(CharacterSettings.serializer(), settings)
        assertEquals(settings, SavedFormat.json.decodeFromString(CharacterSettings.serializer(), saved))
    }

    @Test
    fun aLinkIsReturnedTrimmedAndOneWithoutASchemeIsRefused() {
        val padded = CharacterSettings(characterSheetLink = "\t HTTPS://example.com/sheet \u00A0")
        assertEquals("HTTPS://example.com/sheet", padded.characterSheetURL)
        assertNotNull(CharacterSettings(characterSheetLink = "https://example.com/a b").characterSheetURL)
        assertNotNull(CharacterSettings(characterSheetLink = "http://example.com").characterSheetURL)
        assertNull(CharacterSettings(characterSheetLink = "example.com/sheet").characterSheetURL)
        assertNull(CharacterSettings(characterSheetLink = "1http://example.com").characterSheetURL)
    }
}
