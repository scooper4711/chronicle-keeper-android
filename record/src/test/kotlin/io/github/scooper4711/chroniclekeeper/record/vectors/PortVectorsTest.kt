package io.github.scooper4711.chroniclekeeper.record.vectors

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * Keeps the port in step with what the Apple app works out for the demo account: the Kotlin builds the same vectors
 * from its own demo data and compares them with the files the Apple app wrote, value for value. The files are
 * copies, never edited and never written here.
 */
class PortVectorsTest {
    private val files = Json

    /** Differences between the port and the vectors that are known and not yet fixed: file and path, with why. */
    private val knownDifferences: Map<String, String> = emptyMap()

    @Test
    fun eachCharactersResultsMatchTheVectors() {
        val characters = PortVectors.characters()
        assertEquals(8, characters.size)
        // A renumbered or dropped character mustn't leave its old file behind for the port to look for.
        val names = vectorFolder("characters").list().orEmpty().toSet()
        assertEquals(characters.keys.map { "$it.json" }.toSet(), names)
        for ((number, vector) in characters) {
            check(PortVectors.element(vector), file = "characters/$number.json")
        }
    }

    @Test
    fun whoCanPlayMatchesTheVectors() {
        val vectors = PortVectors.whoCanPlay()
        assertEquals(3, vectors.size)
        check(PortVectors.element(vectors), file = "who-can-play.json")
    }

    /** The vectors hold every kind of result the port must get right, so none is missing from the demo. */
    @Test
    fun theDemoCoversEveryKindOfResult() {
        val characters = PortVectors.characters().values
        val sessions = characters.flatMap { it.sessions }
        val lines = characters.flatMap { character -> character.ledger.groups.flatMap { it.lines } }
        assertTrue(sessions.any { it.duplicateOf != null })
        assertTrue(sessions.any { it.isOutOfLevelRange })
        assertTrue(sessions.any { !it.isReported })
        assertTrue(sessions.map { it.trackSource }.toSet().containsAll(listOf("inferred", "chronicle", "campaignRule")))
        assertTrue(lines.map { it.type }.toSet().containsAll(listOf("earned", "purchase", "sale")))
        assertEquals(setOf("aboveLevel", "notCommon"), lines.flatMap { it.marks.orEmpty() }.map { it.type }.toSet())
        assertTrue(characters.any { it.claimableRewards.isNotEmpty() })
        val eligibilities = PortVectors.whoCanPlay().flatMap { it.candidates }.map { it.eligibility }.toSet()
        assertEquals(setOf("eligible", "alreadyPlayed", "outsideLevels"), eligibilities)
    }

    private fun check(computed: JsonElement, file: String) {
        val saved = files.parseToJsonElement(vectorFile(file).readText(Charsets.UTF_8))
        val difference = JsonComparer.firstDifference(saved, computed)?.let { "$file: $it" }
        if (difference == null) return
        val known = knownDifferences.entries.firstOrNull { difference.startsWith(it.key) }
        assertNotNull(known, "$difference (a difference from what the Apple app works out)")
    }

    private fun vectorFile(path: String): File = File(vectorFolder(), path)

    private fun vectorFolder(path: String = ""): File {
        val url = PortVectorsTest::class.java.getResource("/port-vectors/$path")
            ?: error("Loading the vectors $path: not on the class path")
        return File(url.toURI())
    }
}
