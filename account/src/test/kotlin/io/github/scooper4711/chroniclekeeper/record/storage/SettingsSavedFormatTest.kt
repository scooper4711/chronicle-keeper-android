package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException

/** What the settings' saved types read and refuse; the files themselves are checked by `SavedFormatTest`. */
class SettingsSavedFormatTest {
    private fun text(name: String): String =
        checkNotNull(javaClass.getResource("/saved-format/0.1/$name.json")) { "No saved file $name" }.readText()

    private fun refusesAnUnknownKey(name: String, serializer: KSerializer<*>) {
        val newer = text(name).replaceFirst("{", "{\n    \"newest\": 1,")
        assertFailsWith<SerializationException>(name) { SavedFormat.json.decodeFromString(serializer, newer) }
    }

    @Test
    fun aFileWithAKeyThisVersionDoesntKnowIsRefusedForEverySettingsType() {
        refusesAnUnknownKey("CharacterSettings", CharacterSettings.serializer())
        refusesAnUnknownKey("SessionOverride", SessionOverride.serializer())
    }

    @Test
    fun settingsWithoutOptionalsReadAsTheDefaultsAndAnEmptyLedger() {
        val settings = SavedFormat.json.decodeFromString(
            CharacterSettings.serializer(), text("CharacterSettings.without-optionals")
        )
        assertEquals(CharacterSettings(), settings)
        assertEquals(SavedFormat.json.decodeFromString(CharacterSettings.serializer(), "{}"), settings)
    }

    @Test
    fun theLedgerIsNotPartOfTheSettingsFile() {
        val settings = CharacterSettings(wealth = CharacterWealth(startingFunds = 5L))
        val saved = SavedFormat.json.encodeToString(CharacterSettings.serializer(), settings)
        assertEquals(false, saved.contains("wealth"))
        assertEquals(CharacterWealth(), SavedFormat.json.decodeFromString(CharacterSettings.serializer(), saved).wealth)
    }

    @Test
    fun overridesAreSavedInKeyOrderWhateverOrderTheyWereAddedIn() {
        val settings = CharacterSettings(
            overrides = mapOf("b" to SessionOverride(Track.Slow), "a" to SessionOverride(xp = 1.0))
        )
        val saved = SavedFormat.json.encodeToString(CharacterSettings.serializer(), settings)
        assertEquals(true, saved.indexOf("\"a\"") < saved.indexOf("\"b\""))
    }
}
