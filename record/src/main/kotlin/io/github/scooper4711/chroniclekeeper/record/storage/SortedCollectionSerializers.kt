package io.github.scooper4711.chroniclekeeper.record.storage

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A map saved with its keys in order. A Swift dictionary has no order and a Kotlin map keeps the order things were
 * put in, so without this a saved file would change from one save to the next for the same data.
 */
class SortedMapSerializer<K : Comparable<K>, V>(
    keySerializer: KSerializer<K>,
    valueSerializer: KSerializer<V>
) : KSerializer<Map<K, V>> {
    private val delegate = MapSerializer(keySerializer, valueSerializer)

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Map<K, V>) {
        delegate.serialize(encoder, value.toSortedMap())
    }

    override fun deserialize(decoder: Decoder): Map<K, V> = delegate.deserialize(decoder)
}

/** A set saved as a list in order, for the same reason as `SortedMapSerializer`. */
class SortedSetSerializer<T : Comparable<T>>(elementSerializer: KSerializer<T>) : KSerializer<Set<T>> {
    private val delegate = SetSerializer(elementSerializer)

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Set<T>) {
        delegate.serialize(encoder, value.toSortedSet())
    }

    override fun deserialize(decoder: Decoder): Set<T> = delegate.deserialize(decoder)
}
