package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.adventures.ChronicleNumbers
import io.github.scooper4711.chroniclekeeper.record.storage.SortedMapSerializer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encoding.Decoder

private val sorted = SortedMapSerializer(String.serializer(), Int.serializer())

/** The Chronicle numbers the player typed, with their keys in order. One that no Chronicle can have reads as none. */
internal object TypedNumbersSerializer : KSerializer<Map<String, Int>> by sorted {
    override fun deserialize(decoder: Decoder): Map<String, Int> =
        sorted.deserialize(decoder).filterValues { it in ChronicleNumbers.allowed }
}
