package io.github.scooper4711.chroniclekeeper.record.models

import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import kotlinx.serialization.Serializable

/** A boon the player has bought or earned, as the Boons tab lists it, with the link to its PDF. */
@Serializable
data class Boon(
    /** The character's name; the Boons tab doesn't show the character number. */
    val characterName: String,
    val name: String,
    val summary: String,
    val quantity: Int,
    val isConsumable: Boolean,
    /** Uses left on a consumable boon, when the site shows a number. */
    val remainingUses: Int?,
    /** The link to the boon's PDF, as text. */
    val downloadURL: String
) {
    constructor(fields: BoonFields) : this(
        characterName = fields.characterName,
        name = fields.name,
        summary = fields.summary,
        quantity = fields.quantity,
        isConsumable = fields.isConsumable,
        remainingUses = fields.remainingUses,
        downloadURL = fields.downloadURL
    )

    /**
     * paizo.com's own keys for the character and the reward, from the download link; they stay the same across
     * refreshes. The name stands in when the link has neither.
     */
    val id: String
        get() {
            val items = queryItems(downloadURL)
            val keys = listOf("character", "reward").mapNotNull { key ->
                items.firstOrNull { it.first == key }?.second
            }
            return if (keys.size == 2) keys.joinToString("/") else "$characterName/$name"
        }

    private fun queryItems(link: String): List<Pair<String, String?>> {
        return try {
            URI(link).rawQuery.orEmpty().split("&").filter { it.isNotEmpty() }.map { item ->
                val value = if ("=" in item) item.substringAfter("=") else null
                decode(item.substringBefore("=")) to value?.let(::decode)
            }
        } catch (_: URISyntaxException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun decode(text: String): String = URLDecoder.decode(text, "UTF-8")
}

/** The values a `Boon` is made from, so it isn't built from a long argument list. */
data class BoonFields(
    val characterName: String = "",
    val name: String = "",
    val summary: String = "",
    val quantity: Int = 1,
    val isConsumable: Boolean = false,
    val remainingUses: Int? = null,
    val downloadURL: String = "file:///"
)
