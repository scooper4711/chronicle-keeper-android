package io.github.scooper4711.chroniclekeeper.record.models

import java.util.Locale
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * An Organized Play campaign, as the My Organized Play pages name it.
 *
 * Saved as one text: `pathfinder2`, or `other:` followed by the site's code for a campaign the app doesn't know.
 */
@Serializable(with = CampaignSerializer::class)
sealed interface Campaign {
    data object Pathfinder1 : Campaign
    data object Pathfinder2 : Campaign
    data object Starfinder1 : Campaign
    data object Starfinder2 : Campaign
    data class Other(val code: String) : Campaign

    val displayName: String
        get() = when (this) {
            Pathfinder1 -> "Pathfinder Society (1st Edition)"
            Pathfinder2 -> "Pathfinder Society (2nd Edition)"
            Starfinder1 -> "Starfinder Society (1st Edition)"
            Starfinder2 -> "Starfinder Society (2nd Edition)"
            is Other -> code
        }

    val shortName: String
        get() = when (this) {
            Pathfinder1 -> "PFS1"
            Pathfinder2 -> "PFS2"
            Starfinder1 -> "SFS1"
            Starfinder2 -> "SFS2"
            is Other -> code
        }

    /** The order campaigns appear in the sidebar. */
    val sortOrder: Int
        get() = when (this) {
            Pathfinder2 -> 0
            Starfinder2 -> 1
            Pathfinder1 -> 2
            Starfinder1 -> 3
            is Other -> 4
        }

    companion object {
        /** Reads the code the site uses in the Summary table and in the Points column ("PFS(2ed)", "SFS2", …). */
        operator fun invoke(code: String): Campaign {
            val trimmed = code.trim()
            return when (trimmed.uppercase(Locale.ROOT)) {
                "PFS", "PFS(1ED)", "PFS1" -> Pathfinder1
                "PFS(2ED)", "PFS2" -> Pathfinder2
                "SFS", "SFS(1ED)", "SFS1" -> Starfinder1
                "SFS2", "SFS(2ED)" -> Starfinder2
                else -> Other(trimmed)
            }
        }
    }
}

/** Saves a campaign as one text, so `Other` needs no wrapper object and still reads back as itself. */
object CampaignSerializer : KSerializer<Campaign> {
    private const val OTHER_PREFIX = "other:"

    private val saved = mapOf(
        "pathfinder1" to Campaign.Pathfinder1,
        "pathfinder2" to Campaign.Pathfinder2,
        "starfinder1" to Campaign.Starfinder1,
        "starfinder2" to Campaign.Starfinder2
    )

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Campaign", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Campaign) {
        val text = saved.entries.firstOrNull { it.value == value }?.key ?: OTHER_PREFIX + (value as Campaign.Other).code
        encoder.encodeString(text)
    }

    override fun deserialize(decoder: Decoder): Campaign {
        val text = decoder.decodeString()
        return saved[text]
            ?: if (text.startsWith(OTHER_PREFIX)) Campaign.Other(text.removePrefix(OTHER_PREFIX))
            else throw SerializationException("Reading a campaign: \"$text\" is not a campaign this version saves")
    }
}
