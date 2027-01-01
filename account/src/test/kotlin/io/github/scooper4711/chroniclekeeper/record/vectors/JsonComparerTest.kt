package io.github.scooper4711.chroniclekeeper.record.vectors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** The comparer of the vectors, tested on its own so that one that always says "equal" can't pass. */
class JsonComparerTest {
    private fun parse(text: String): JsonElement = Json.parseToJsonElement(text)

    private fun difference(file: String, computed: String): String? =
        JsonComparer.firstDifference(parse(file), parse(computed))

    @Test
    fun equalTreesHaveNoDifference() {
        val text = """{"a": [1, 2.5, "x", true, null], "b": {"c": "d"}}"""
        assertNull(difference(text, text))
    }

    @Test
    fun aWholeNumberEqualsTheSameNumberWithADecimalPoint() {
        assertNull(difference("""{"xp": 4}""", """{"xp": 4.0}"""))
        assertNull(difference("""{"xp": 4.0}""", """{"xp": 4}"""))
    }

    @Test
    fun aChangedValueNamesItsPathAndBothValues() {
        val text = difference("""{"sessions": [{"xp": 1}, {"xp": 4}]}""", """{"sessions": [{"xp": 1}, {"xp": 3}]}""")
        assertEquals("sessions[1].xp: file 4, computed 3", text)
    }

    @Test
    fun aMissingKeyDiffersFromAnyValueIncludingNull() {
        assertEquals("a: file null, computed missing", difference("""{"a": null}""", "{}"))
        assertEquals("a: file missing, computed 0", difference("{}", """{"a": 0}"""))
    }

    @Test
    fun aLongerListDiffersAtTheFirstIndexOneLacks() {
        val text = difference("""{"a": [1, 2, 3]}""", """{"a": [1, 2]}""")
        assertEquals("a[2]: file 3, computed missing (file has 3 items, computed 2)", text)
    }

    @Test
    fun aNumberAndItsTextDiffer() {
        assertEquals("a: file 1, computed \"1\"", difference("""{"a": 1}""", """{"a": "1"}"""))
    }

    @Test
    fun aWholeFileOfAnotherKindDiffers() {
        assertEquals("(whole file): file [], computed {}", difference("[]", "{}"))
    }
}
