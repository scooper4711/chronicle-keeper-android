package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.serializer

/**
 * The files of a released version are never edited: `saved-format/<version>/` holds what that version wrote, as
 * made-up data. A later version adds a folder of its own and must still read every older one, because users' data has
 * to survive an update. A later folder holds only the files whose form changed (`SavedFormat02Test`); every other
 * type's file is the newest older folder's. Each file ends in one newline, which the editors and git want and the
 * encoder doesn't write.
 */
class SavedFormatTest {
    private val version = "0.1"

    private fun text(name: String): String =
        checkNotNull(javaClass.getResource("/saved-format/$version/$name.json")) { "No saved file $name" }.readText()

    private inline fun <reified T> read(name: String): T =
        SavedFormat.json.decodeFromString(SavedFiles.all.first { it.name == name }.serializer, text(name)) as T

    @Test
    fun `every type of the models package has a saved file`() {
        val names = SavedFiles.all.map { it.name }
        assertTrue(names.size == names.toSet().size, "each file once")
        assertEquals(27, names.size)
    }

    @Test
    fun `a saved file reads back as its value and writes back byte for byte`() {
        for (file in SavedFiles.all) {
            @Suppress("UNCHECKED_CAST")
            val saved = file as SavedFile<Any?>
            val content = text(saved.name)
            assertEquals(saved.value, SavedFormat.json.decodeFromString(saved.serializer, content), saved.name)
            assertEquals(content, SavedFormat.json.encodeToString(saved.serializer, saved.value) + "\n", saved.name)
        }
    }

    @Test
    fun `a boon without optionals reads as null`() {
        assertNull(read<Boon>("Boon.without-optionals").remainingUses)
        assertEquals(1, read<Boon>("Boon").remainingUses)
    }

    @Test
    fun `a session without optionals reads as null and keeps a campaign it doesn't know`() {
        val session = read<PlayedSession>("PlayedSession.without-optionals")
        assertNull(session.date)
        assertNull(session.reputation)
        assertNull(session.unreportedID)
        assertEquals(Campaign.Other("XYZ"), session.campaign)
        assertEquals(Instant.parse("2026-01-15T18:30:00Z"), read<PlayedSession>("PlayedSession").date)
    }

    @Test
    fun `a catalog keeps its moment to the second in UTC`() {
        val catalog = read<RewardCatalog>("RewardCatalog")
        assertEquals(Instant.parse("2026-01-20T08:00:00Z"), catalog.fetchedAt)
        val withFraction = catalog.copy(fetchedAt = Instant.parse("2026-01-20T08:00:00.789Z"))
        val saved = SavedFormat.json.encodeToString(RewardCatalog.serializer(), withFraction)
        assertTrue("\"fetchedAt\": \"2026-01-20T08:00:00Z\"" in saved)
    }

    @Test
    fun `a file with a key this version doesn't know is refused`() {
        val newer = text("LevelRange").replace("\"lowest\"", "\"newest\": 1,\n    \"lowest\"")
        assertFailsWith<SerializationException> {
            SavedFormat.json.decodeFromString(LevelRange.serializer(), newer)
        }
    }

    @Test
    fun `a campaign that is not saved text is refused`() {
        assertFailsWith<SerializationException> { SavedFormat.json.decodeFromString(Campaign.serializer(), "\"mars\"") }
        assertEquals("text", SavedFormat.json.decodeFromString(String.serializer(), "\"text\""))
    }

    @Test
    fun `a moment that is not a date is refused as unreadable saved text`() {
        for (damaged in listOf("yesterday", "2026-11-21", "2026-13-40T09:30:00Z", "")) {
            val error = assertFailsWith<SerializationException>(damaged) {
                SavedFormat.json.decodeFromString(SecondInstantSerializer, "\"$damaged\"")
            }
            assertTrue(error.message.orEmpty().startsWith("Reading a moment: \"$damaged\""), error.message)
        }
        assertEquals(
            Instant.parse("2026-11-21T09:30:00Z"),
            SavedFormat.json.decodeFromString(SecondInstantSerializer, "\"2026-11-21T09:30:00Z\""),
        )
    }
}
