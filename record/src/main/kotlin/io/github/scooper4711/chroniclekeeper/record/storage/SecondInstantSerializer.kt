package io.github.scooper4711.chroniclekeeper.record.storage

import java.time.Instant
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** A moment saved as ISO 8601 text to the second in UTC ("2026-11-21T09:30:00Z"); a fraction of a second is dropped. */
object SecondInstantSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeString(value.truncatedTo(ChronoUnit.SECONDS).toString())
    }

    /**
     * Damaged text is refused as every other unreadable part of a saved file is, with a `SerializationException`, so
     * a reader that sets a file aside when it can't be read also catches a broken date.
     */
    override fun deserialize(decoder: Decoder): Instant {
        val text = decoder.decodeString()
        try {
            return Instant.parse(text)
        } catch (error: DateTimeParseException) {
            throw SerializationException("Reading a moment: \"$text\" is not ISO 8601 text", error)
        }
    }
}
